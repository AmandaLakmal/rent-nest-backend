package com.rentnest.rentnest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;

class PropertyTests extends ApiTest {

    @Test
    void companyACannotReachAnythingOfCompanyB() throws Exception {
        MockHttpSession a = signUp("alpha");
        MockHttpSession b = signUp("beta");
        long ownerA = userId("admin@alpha.lk");
        long ownerB = userId("admin@beta.lk");
        long property = createProperty(b, ownerB);
        long unit = createUnit(b, property, "45000", "AVAILABLE");
        postAs(null, "/api/public/listings/" + unit + "/enquiries",
                "{\"name\":\"V\",\"phone\":\"0771234567\",\"message\":\"Hi\"}").andExpect(status().isCreated());
        Long enquiry = jdbc.queryForObject("select id from enquiries", Long.class);

        getAs(a, "/api/properties").andExpect(jsonPath("$.items", hasSize(0)));
        getAs(a, "/api/properties/" + property).andExpect(status().isNotFound());
        putAs(a, "/api/properties/" + property, propertyJson(ownerA)).andExpect(status().isNotFound());
        putAs(a, "/api/properties/" + property + "/managers", "{\"userIds\":[]}").andExpect(status().isNotFound());
        deleteAs(a, "/api/properties/" + property).andExpect(status().isNotFound());
        postAs(a, "/api/properties/" + property + "/units", unitJson("1", "AVAILABLE")).andExpect(status().isNotFound());
        getAs(a, "/api/units/" + unit).andExpect(status().isNotFound());
        putAs(a, "/api/units/" + unit, unitJson("1", "AVAILABLE")).andExpect(status().isNotFound());
        deleteAs(a, "/api/units/" + unit).andExpect(status().isNotFound());
        getAs(a, "/api/enquiries").andExpect(jsonPath("$.items", hasSize(0)));
        putAs(a, "/api/enquiries/" + enquiry, "{\"status\":\"CLOSED\"}").andExpect(status().isNotFound());
        // A landlord from another company cannot be chosen.
        postAs(a, "/api/properties", propertyJson(ownerB)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.landlordId").exists());
        getAs(b, "/api/units/" + unit).andExpect(jsonPath("$.monthlyRent").value(45000.0));
    }

    @Test
    void companyACannotSeeThePeopleOrTheAuditLogOfCompanyB() throws Exception {
        MockHttpSession a = signUp("alpha");
        MockHttpSession b = signUp("beta");
        join(b, "m@beta.lk", "PROPERTY_MANAGER");
        long unit = createUnit(b, createProperty(b, userId("admin@beta.lk")), "45000", "AVAILABLE");
        putAs(b, "/api/units/" + unit, unitJson("47500", "AVAILABLE")).andExpect(status().isOk());

        // Company B has something to hide.
        getAs(b, "/api/audit-logs").andExpect(status().isOk()).andExpect(jsonPath("$.items", hasSize(1)));
        getAs(b, "/api/properties/people").andExpect(jsonPath("$.managers", hasSize(1)));

        getAs(a, "/api/audit-logs").andExpect(status().isOk()).andExpect(jsonPath("$.items", hasSize(0)));
        getAs(a, "/api/properties/people").andExpect(status().isOk())
                .andExpect(jsonPath("$.landlords", hasSize(1)))
                .andExpect(jsonPath("$.landlords[0].id").value(userId("admin@alpha.lk")))
                .andExpect(jsonPath("$.managers", hasSize(0)));
    }

    @Test
    void landlordsAndManagersSeeOnlyTheirOwnProperties() throws Exception {
        MockHttpSession admin = signUp("alpha");
        MockHttpSession landlord = join(admin, "l@alpha.lk", "LANDLORD");
        MockHttpSession other = join(admin, "o@alpha.lk", "LANDLORD");
        MockHttpSession manager = join(admin, "m@alpha.lk", "PROPERTY_MANAGER");
        long property = createProperty(landlord, userId("l@alpha.lk"));
        long unit = createUnit(landlord, property, "45000", "AVAILABLE");
        String path = "/api/properties/" + property;

        getAs(admin, path).andExpect(status().isOk());
        getAs(other, path).andExpect(status().isNotFound());
        getAs(other, "/api/units/" + unit).andExpect(status().isNotFound());
        putAs(other, "/api/units/" + unit, unitJson("1", "AVAILABLE")).andExpect(status().isNotFound());
        getAs(manager, path).andExpect(status().isNotFound());

        String assign = "{\"userIds\":[" + userId("m@alpha.lk") + "]}";
        putAs(landlord, path + "/managers", assign).andExpect(status().isForbidden());
        putAs(admin, path + "/managers", assign).andExpect(status().isOk())
                .andExpect(jsonPath("$.managers", hasSize(1)));
        putAs(admin, path + "/managers", assign).andExpect(status().isOk());
        getAs(manager, "/api/properties").andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].available").value(1));
        getAs(manager, "/api/units/" + unit).andExpect(status().isOk());
        putAs(admin, path + "/managers", "{\"userIds\":[]}").andExpect(status().isOk());
        getAs(manager, path).andExpect(status().isNotFound());
    }

    @Test
    void aLandlordCannotAddAPropertyForSomebodyElse() throws Exception {
        MockHttpSession admin = signUp("alpha");
        MockHttpSession landlord = join(admin, "l@alpha.lk", "LANDLORD");
        postAs(landlord, "/api/properties", propertyJson(userId("admin@alpha.lk"))).andExpect(status().isBadRequest());
        long own = createProperty(landlord, userId("l@alpha.lk"));
        putAs(landlord, "/api/properties/" + own, propertyJson(userId("admin@alpha.lk")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void aManagerSeesThePropertyTheyAdd() throws Exception {
        MockHttpSession admin = signUp("alpha");
        MockHttpSession manager = join(admin, "m@alpha.lk", "PROPERTY_MANAGER");
        long property = createProperty(manager, userId("admin@alpha.lk"));
        getAs(manager, "/api/properties/" + property).andExpect(status().isOk());
    }

    @Test
    void tenantsAndWorkersCannotUsePropertyPages() throws Exception {
        MockHttpSession admin = signUp("alpha");
        for (String role : new String[] {"TENANT", "WORKER"}) {
            MockHttpSession user = join(admin, role.toLowerCase() + "@alpha.lk", role);
            for (String path : new String[] {"properties", "enquiries", "audit-logs", "properties/people"}) {
                getAs(user, "/api/" + path).andExpect(status().isForbidden());
            }
        }
    }

    @Test
    void everyRentChangeIsInTheAuditLogAndNothingElse() throws Exception {
        MockHttpSession admin = signUp("alpha");
        MockHttpSession landlord = join(admin, "l@alpha.lk", "LANDLORD");
        MockHttpSession other = join(admin, "o@alpha.lk", "LANDLORD");
        long property = createProperty(landlord, userId("l@alpha.lk"));
        long unit = createUnit(landlord, property, "45000", "AVAILABLE");
        putAs(landlord, "/api/units/" + unit, unitJson("45000.00", "UNLISTED")).andExpect(status().isOk());
        putAs(landlord, "/api/units/" + unit, unitJson("47500.50", "UNLISTED")).andExpect(status().isOk());

        getAs(admin, "/api/audit-logs").andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].oldValue").value("45000.00"))
                .andExpect(jsonPath("$.items[0].newValue").value("47500.50"))
                .andExpect(jsonPath("$.items[0].entityName").value("Annexe A, Lake House"))
                .andExpect(jsonPath("$.items[0].userName").value("Kamala Silva"));
        getAs(landlord, "/api/audit-logs").andExpect(jsonPath("$.items", hasSize(1)));
        getAs(other, "/api/audit-logs").andExpect(jsonPath("$.items", hasSize(0)));
        deleteAs(admin, "/api/audit-logs").andExpect(status().isMethodNotAllowed());
        deleteAs(admin, "/api/audit-logs/1").andExpect(status().isNotFound());
    }

    @Test
    void anOccupiedUnitIsProtected() throws Exception {
        MockHttpSession admin = signUp("alpha");
        long property = createProperty(admin, userId("admin@alpha.lk"));
        long unit = createUnit(admin, property, "45000", "AVAILABLE");
        putAs(admin, "/api/units/" + unit, unitJson("45000", "OCCUPIED")).andExpect(status().isBadRequest());

        jdbc.update("update units set status = 'OCCUPIED'");
        putAs(admin, "/api/units/" + unit, unitJson("45000", "AVAILABLE")).andExpect(status().isBadRequest());
        putAs(admin, "/api/units/" + unit, unitJson("46000", "OCCUPIED")).andExpect(status().isOk());
        deleteAs(admin, "/api/units/" + unit).andExpect(status().isUnprocessableContent());
        deleteAs(admin, "/api/properties/" + property).andExpect(status().isUnprocessableContent());
    }

    @Test
    void anArchivedPropertyDisappearsButIsKept() throws Exception {
        MockHttpSession admin = signUp("alpha");
        long property = createProperty(admin, userId("admin@alpha.lk"));
        long unit = createUnit(admin, property, "45000", "AVAILABLE");
        deleteAs(admin, "/api/properties/" + property).andExpect(status().isNoContent());
        getAs(admin, "/api/properties/" + property).andExpect(status().isNotFound());
        getAs(admin, "/api/units/" + unit).andExpect(status().isNotFound());
        getAs(null, "/api/public/listings/" + unit).andExpect(status().isNotFound());
        assertThat(jdbc.queryForObject("select count(*) from units", Integer.class)).isEqualTo(1);
    }

    @Test
    void aBadUnitFormNamesEachField() throws Exception {
        MockHttpSession admin = signUp("alpha");
        long property = createProperty(admin, userId("admin@alpha.lk"));
        postAs(admin, "/api/properties/" + property + "/units",
                "{\"name\":\"\",\"bedrooms\":-1,\"monthlyRent\":0,\"status\":\"AVAILABLE\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.monthlyRent").value("Rent must be more than 0"))
                .andExpect(jsonPath("$.fields.name").exists()).andExpect(jsonPath("$.fields.type").exists())
                .andExpect(jsonPath("$.fields.bedrooms").exists()).andExpect(jsonPath("$.fields.bathrooms").exists());
        postAs(admin, "/api/properties/" + property + "/units", unitJson("10.555", "AVAILABLE"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fields.monthlyRent").exists());
    }

    @Test
    void aTourIsRememberedOnce() throws Exception {
        MockHttpSession admin = signUp("alpha");
        putAs(admin, "/api/me/tours/add-property", null).andExpect(status().isNoContent());
        putAs(admin, "/api/me/tours/add-property", null).andExpect(status().isNoContent());
        putAs(admin, "/api/me/tours/BAD", null).andExpect(status().isBadRequest());
        getAs(admin, "/api/me/tours").andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0]").value("add-property"));
    }
}
