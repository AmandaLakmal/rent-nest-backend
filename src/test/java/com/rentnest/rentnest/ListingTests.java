package com.rentnest.rentnest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.rentnest.rentnest.entity.enums.UnitFeature;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.ResultActions;

class ListingTests extends ApiTest {
    private static final String LISTINGS = "/api/public/listings";

    @TempDir
    static Path uploads;

    private MockHttpSession admin;
    private long property;
    private long unit;

    @DynamicPropertySource
    static void uploadFolder(DynamicPropertyRegistry registry) {
        registry.add("rentnest.upload-dir", uploads::toString);
    }

    @BeforeEach
    void oneListing() throws Exception {
        admin = signUp("alpha");
        property = createProperty(admin, userId("admin@alpha.lk"));
        unit = createUnit(admin, property, "45000", "AVAILABLE");
    }

    @Test
    void visitorsSeeOnlyAvailableUnits() throws Exception {
        createUnit(admin, property, "10000", "UNLISTED");
        long rented = createUnit(admin, property, "20000", "AVAILABLE");
        jdbc.update("update units set status = 'OCCUPIED' where id = ?", rented);

        getAs(null, LISTINGS).andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].title").value("Annexe in Nugegoda"));
        getAs(null, LISTINGS + "/" + rented).andExpect(status().isNotFound());
        getAs(null, LISTINGS + "/areas").andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void theAddressAndInternalNamesAreNeverPublic() throws Exception {
        for (String path : new String[] {LISTINGS, LISTINGS + "/" + unit}) {
            assertThat(getAs(null, path).andReturn().getResponse().getContentAsString())
                    .contains("45000").doesNotContain("Secret Lane", "Lake House", "Annexe A", "Nimal", "alpha.lk");
        }
    }

    @Test
    void filtersCombine() throws Exception {
        getAs(null, LISTINGS + "?area=nugegoda&type=ANNEXE&maxRent=45000").andExpect(jsonPath("$.totalItems").value(1));
        getAs(null, LISTINGS + "?maxRent=44999").andExpect(jsonPath("$.totalItems").value(0));
        getAs(null, LISTINGS + "?type=SHOP").andExpect(jsonPath("$.totalItems").value(0));
        getAs(null, LISTINGS + "?area=Kotte").andExpect(jsonPath("$.totalItems").value(0));
        getAs(null, LISTINGS + "?type=CASTLE").andExpect(status().isBadRequest());
    }

    private long home(String rent, int bedrooms, int bathrooms, String size, String features) throws Exception {
        return idOf(postAs(admin, "/api/properties/" + property + "/units", """
                {"name":"Home","type":"HOUSE","bedrooms":%d,"bathrooms":%d,"floorArea":%s,"features":[%s],
                 "monthlyRent":%s,"status":"AVAILABLE"}""".formatted(bedrooms, bathrooms, size, features, rent)));
    }

    /** The ids that a search finds, in order. */
    private List<Long> find(String search) throws Exception {
        List<Number> ids = JsonPath.read(getAs(null, LISTINGS + "?" + search).andExpect(status().isOk()).andReturn()
                .getResponse().getContentAsString(), "$.items[*].id");
        return ids.stream().map(Number::longValue).toList();
    }

    @Test
    void homesAreFoundByRentRoomsAndSize() throws Exception {
        // The first unit has 1 bedroom, 1 bathroom, a rent of 45,000 and no size.
        long small = home("60000", 2, 1, "800", "");
        long large = home("120000", 4, 3, "2000", "");

        assertThat(find("minRent=45000&maxRent=60000")).containsExactly(small, unit);
        assertThat(find("minRent=45000.01")).containsExactly(large, small);
        assertThat(find("minRent=70000&maxRent=50000")).isEmpty();
        assertThat(find("minBedrooms=2")).containsExactly(large, small);
        assertThat(find("minBathrooms=2")).containsExactly(large);
        assertThat(find("minSize=800")).containsExactly(large, small);
        assertThat(find("maxSize=800")).containsExactly(small);
        assertThat(find("minBedrooms=2&maxRent=100000&minSize=500&type=HOUSE&district=COLOMBO")).containsExactly(small);
    }

    @Test
    void homesNeedEveryChosenFeature() throws Exception {
        long all = home("60000", 2, 1, "800",
                "\"FURNISHED\",\"PARKING\",\"AIR_CONDITIONING\",\"HOT_WATER\",\"PETS_ALLOWED\"");
        for (UnitFeature feature : UnitFeature.values()) {
            long only = home("50000", 1, 1, "500", "\"" + feature + "\"");
            assertThat(find("features=" + feature)).as(feature.name()).containsExactly(only, all);
            getAs(null, LISTINGS + "/" + only).andExpect(jsonPath("$.features", contains(feature.name())));
        }
        assertThat(find("features=PARKING,FURNISHED")).containsExactly(all);
        getAs(admin, "/api/units/" + all).andExpect(jsonPath("$.features", hasSize(5)));

        // A feature that is no longer ticked is removed.
        putAs(admin, "/api/units/" + all, unitJson("60000", "AVAILABLE")).andExpect(status().isOk())
                .andExpect(jsonPath("$.features", hasSize(0)));
        assertThat(find("features=PARKING,FURNISHED")).isEmpty();
    }

    @Test
    void homesCanBeSortedAndLimitedToPhotos() throws Exception {
        long cheap = home("30000", 1, 1, "900", "");
        long costly = home("90000", 1, 1, "400", "");
        assertThat(find("")).containsExactly(costly, cheap, unit);
        assertThat(find("sort=RENT_LOW")).containsExactly(cheap, unit, costly);
        assertThat(find("sort=RENT_HIGH")).containsExactly(costly, unit, cheap);
        // A home without a size comes last.
        assertThat(find("sort=LARGEST")).containsExactly(cheap, costly, unit);
        assertThat(find("sort=RENT_LOW&size=1&page=1")).containsExactly(unit);

        assertThat(find("photos=true")).isEmpty();
        upload(admin, cheap, jpeg(200, 100)).andExpect(status().isCreated());
        assertThat(find("photos=true")).containsExactly(cheap);
        assertThat(find("photos=false")).hasSize(3);
    }

    @Test
    void aSearchThatMakesNoSenseIsRefused() throws Exception {
        for (String search : new String[] {"minRent=cheap", "minBedrooms=x", "features=POOL", "sort=RANDOM"}) {
            getAs(null, LISTINGS + "?" + search).andExpect(status().isBadRequest());
        }
    }

    @Test
    void theDistrictSeparatesTownsWithTheSameName() throws Exception {
        long owner = userId("admin@alpha.lk");
        for (String district : new String[] {"GALLE", "KANDY"}) {
            createUnit(admin, idOf(postAs(admin, "/api/properties", propertyJson(owner, "Same Town", district))),
                    "30000", "AVAILABLE");
        }
        getAs(null, LISTINGS + "?area=Same Town").andExpect(jsonPath("$.totalItems").value(2));
        getAs(null, LISTINGS + "?area=Same Town&district=GALLE").andExpect(jsonPath("$.totalItems").value(1))
                .andExpect(jsonPath("$.items[0].district").value("GALLE"));
        getAs(null, LISTINGS + "?district=COLOMBO").andExpect(jsonPath("$.totalItems").value(1));
        getAs(null, LISTINGS + "?district=JAFFNA").andExpect(jsonPath("$.totalItems").value(0));
        getAs(null, LISTINGS + "?district=ATLANTIS").andExpect(status().isBadRequest());
        getAs(null, LISTINGS + "/" + unit).andExpect(jsonPath("$.district").value("COLOMBO"));
        getAs(null, LISTINGS + "/areas").andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].area").value("Nugegoda"))
                .andExpect(jsonPath("$[0].district").value("COLOMBO"));
    }

    @Test
    void anOlderPropertyWithoutADistrictStillWorks() throws Exception {
        jdbc.update("update properties set district = null");
        getAs(null, LISTINGS).andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].district").isEmpty());
        getAs(null, LISTINGS + "/areas").andExpect(jsonPath("$[0].area").value("Nugegoda"));
        getAs(admin, "/api/properties/" + property).andExpect(status().isOk())
                .andExpect(jsonPath("$.district").isEmpty());

        String body = propertyJson(userId("admin@alpha.lk"));
        putAs(admin, "/api/properties/" + property, body.replace("\"district\":\"COLOMBO\",", ""))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fields.district").exists());
        putAs(admin, "/api/properties/" + property, body).andExpect(status().isOk())
                .andExpect(jsonPath("$.district").value("COLOMBO"));
    }

    @Test
    void theMigrationFillsOnlyTheOldSuggestedAreas() throws Exception {
        long other = idOf(postAs(admin, "/api/properties", propertyJson(userId("admin@alpha.lk"), "Ella", "BADULLA")));
        jdbc.update("update properties set district = null");
        String sql = new ClassPathResource("db/migration/V7__add_district_to_properties.sql")
                .getContentAsString(StandardCharsets.UTF_8);
        jdbc.update(sql.substring(sql.indexOf("UPDATE properties"), sql.lastIndexOf(';')));
        String find = "select district from properties where id = ?";
        assertThat(jdbc.queryForObject(find, String.class, property)).isEqualTo("COLOMBO");
        assertThat(jdbc.queryForObject(find, String.class, other)).isNull();
    }

    @Test
    void anEnquiryNeedsAWayToAnswerAndReachesTheCompany() throws Exception {
        String path = LISTINGS + "/" + unit + "/enquiries";
        postAs(null, path, "{\"name\":\"Ruwan\",\"message\":\"Is it free?\"}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.phone").exists());
        postAs(null, path, "{\"name\":\"Ruwan\",\"phone\":\"\",\"email\":\"r@x.lk\",\"message\":\"Is it free?\"}")
                .andExpect(status().isCreated());

        long id = ((Number) JsonPath.read(getAs(admin, "/api/enquiries?status=NEW")
                .andExpect(jsonPath("$.items[0].name").value("Ruwan"))
                .andExpect(jsonPath("$.items[0].unitName").value("Annexe A"))
                .andReturn().getResponse().getContentAsString(), "$.items[0].id")).longValue();
        putAs(admin, "/api/enquiries/" + id, "{\"status\":\"CONTACTED\"}").andExpect(status().isOk());
        getAs(admin, "/api/enquiries?status=NEW").andExpect(jsonPath("$.items", hasSize(0)));
    }

    @Test
    void enquiriesAreLimitedAndNeedAnAvailableUnit() throws Exception {
        String body = "{\"name\":\"R\",\"phone\":\"0771234567\",\"message\":\"Hi\"}";
        for (int i = 0; i < 10; i++) {
            postAs(null, LISTINGS + "/" + (999_000 + i) + "/enquiries", body).andExpect(status().isNotFound());
        }
        postAs(null, LISTINGS + "/" + unit + "/enquiries", body).andExpect(status().isTooManyRequests());
    }

    @Test
    void aPhotoIsRebuiltWithoutHiddenData() throws Exception {
        byte[] original = withHiddenText(jpeg(2400, 1200), "GPS 6.8649N 79.8997E");
        long photo = idOf(upload(admin, unit, original).andExpect(status().isCreated()));

        byte[] shown = getAs(null, LISTINGS + "/" + unit + "/photos/" + photo).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
        assertThat(new String(original, StandardCharsets.ISO_8859_1)).contains("GPS 6.8649N");
        assertThat(new String(shown, StandardCharsets.ISO_8859_1)).doesNotContain("GPS");
        BufferedImage picture = ImageIO.read(new ByteArrayInputStream(shown));
        assertThat(picture.getWidth()).isEqualTo(1600);
        assertThat(picture.getHeight()).isEqualTo(800);
    }

    @Test
    void photosFollowThePermissionOfTheirUnit() throws Exception {
        long photo = idOf(upload(admin, unit, jpeg(20, 20)));
        Long file = jdbc.queryForObject("select id from files", Long.class);
        MockHttpSession other = signUp("beta");
        MockHttpSession tenant = join(admin, "t@alpha.lk", "TENANT");

        getAs(admin, "/api/files/" + file).andExpect(status().isOk());
        getAs(null, "/api/files/" + file).andExpect(status().isUnauthorized());
        getAs(other, "/api/files/" + file).andExpect(status().isNotFound());
        getAs(tenant, "/api/files/" + file).andExpect(status().isNotFound());
        upload(other, unit, jpeg(20, 20)).andExpect(status().isNotFound());
        deleteAs(other, "/api/units/" + unit + "/photos/" + photo).andExpect(status().isNotFound());

        putAs(admin, "/api/units/" + unit, unitJson("45000", "UNLISTED"));
        getAs(null, LISTINGS + "/" + unit + "/photos/" + photo).andExpect(status().isNotFound());
        getAs(admin, "/api/files/" + file).andExpect(status().isOk());
    }

    @Test
    void onlyRealPicturesAreAcceptedAndNothingIsLeftBehind() throws Exception {
        long before = storedFiles();
        upload(admin, unit, "<script>alert(1)</script>".getBytes()).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.file").value("Choose a JPG or PNG photo"));
        upload(admin, unit, new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0, 1, 2}).andExpect(status().isBadRequest());
        upload(admin, unit, new byte[0]).andExpect(status().isBadRequest());

        long photo = 0;
        for (int i = 0; i < 10; i++) {
            photo = idOf(upload(admin, unit, jpeg(10, 10)).andExpect(status().isCreated()));
        }
        upload(admin, unit, jpeg(10, 10)).andExpect(status().isUnprocessableContent());
        assertThat(storedFiles()).isEqualTo(before + 10);
        deleteAs(admin, "/api/units/" + unit + "/photos/" + photo).andExpect(status().isNoContent());
        assertThat(storedFiles()).isEqualTo(before + 9);
        assertThat(jdbc.queryForObject("select count(*) from files", Integer.class)).isEqualTo(9);
    }

    private ResultActions upload(MockHttpSession session, long unitId, byte[] content) throws Exception {
        return send(multipart("/api/units/" + unitId + "/photos")
                .file(new MockMultipartFile("file", "../../photo.jpg", "image/jpeg", content)), session, null);
    }

    private static long storedFiles() throws Exception {
        try (Stream<Path> files = Files.list(uploads)) {
            return files.count();
        }
    }

    private static byte[] jpeg(int width, int height) throws Exception {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB), "jpg", output);
        return output.toByteArray();
    }

    /** Adds a comment block after the first two bytes, in the place where phones save hidden data. */
    private static byte[] withHiddenText(byte[] jpeg, String text) {
        byte[] hidden = text.getBytes(StandardCharsets.US_ASCII);
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        output.write(jpeg, 0, 2);
        output.write(0xFF);
        output.write(0xFE);
        output.write(0);
        output.write(hidden.length + 2);
        output.writeBytes(hidden);
        output.write(jpeg, 2, jpeg.length - 2);
        return output.toByteArray();
    }
}
