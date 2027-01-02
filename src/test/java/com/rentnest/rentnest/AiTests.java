package com.rentnest.rentnest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.rentnest.rentnest.entity.enums.RepairCategory;
import com.rentnest.rentnest.entity.enums.RepairUrgency;
import com.rentnest.rentnest.exception.AiUnavailableException;
import com.rentnest.rentnest.integration.ai.AiClient;
import com.rentnest.rentnest.service.impl.AiServiceImpl.LeaseAnswer;
import com.rentnest.rentnest.service.impl.AiServiceImpl.Suggestion;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Import(AiTests.FakeAi.class)
class AiTests extends ApiTest {
    private static final String CLAUSE = "The tenant must tell the landlord one month before leaving.";

    /** Answers with what the test chose, and remembers what it was sent. */
    @TestConfiguration
    static class FakeAi {
        final AtomicInteger calls = new AtomicInteger();
        volatile boolean ready;
        volatile boolean inTransaction;
        volatile Object answer;
        volatile Map<String, ?> sent;

        @Bean
        @Primary
        AiClient testAiClient() {
            return new AiClient() {
                @Override
                public boolean isReady() {
                    return ready;
                }

                @Override
                public <T> T ask(String instructions, Map<String, ?> information, Class<T> type) {
                    calls.incrementAndGet();
                    sent = information;
                    inTransaction |= TransactionSynchronizationManager.isActualTransactionActive();
                    if (answer == null) {
                        throw new AiUnavailableException("The AI helper is not available now", null);
                    }
                    return type.cast(answer);
                }
            };
        }
    }

    @Autowired FakeAi ai;

    private MockHttpSession admin;
    private MockHttpSession tenant;
    private long unit;
    private long lease;

    @BeforeEach
    void company() throws Exception {
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Colombo"));
        ai.calls.set(0);
        ai.ready = true;
        ai.inTransaction = false;
        ai.answer = new Suggestion(RepairCategory.PLUMBING, RepairUrgency.URGENT, "The kitchen tap leaks.",
                "Is the water still running?");
        admin = signUp("alpha");
        tenant = join(admin, "t@alpha.lk", "TENANT");
        unit = createUnit(admin, createProperty(admin, userId("admin@alpha.lk")), "50000", "AVAILABLE");
        lease = rentOut(admin, unit, userId("t@alpha.lk"), today.minusDays(3), today.plusYears(1), 2);
        jdbc.update("insert into lease_clauses (company_id, lease_id, clause_number, text, created_at)"
                + " select company_id, id, 1, ?, now(6) from leases", CLAUSE);
    }

    @Test
    void anotherCompanyCannotUseTheAiOnOurRecords() throws Exception {
        long repair = report();
        MockHttpSession b = signUp("beta");
        MockHttpSession tenantB = join(b, "t@beta.lk", "TENANT");
        MockHttpSession neighbour = join(admin, "n@alpha.lk", "TENANT");
        for (MockHttpSession other : List.of(b, tenantB, neighbour)) {
            suggest(other, repair).andExpect(status().isNotFound());
            answer(other, repair, "Yes").andExpect(status().isNotFound());
        }
        ask(tenantB, "Can I leave?").andExpect(status().isNotFound());
        ask(neighbour, "Can I leave?").andExpect(status().isNotFound());
        ask(admin, "Can I leave?").andExpect(status().isForbidden());
        suggest(join(admin, "w@alpha.lk", "WORKER"), repair).andExpect(status().isForbidden());
        assertThat(ai.calls).hasValue(0);
    }

    @Test
    void aSuggestionChangesNothingAndTheTenantSeesOnlyTheQuestion() throws Exception {
        long repair = report();
        suggest(tenant, repair).andExpect(status().isOk())
                .andExpect(jsonPath("$.suggestion.question").value("Is the water still running?"))
                .andExpect(jsonPath("$.suggestion.summary").isEmpty())
                .andExpect(jsonPath("$.suggestion.urgency").isEmpty());
        assertThat(ai.sent.toString()).contains("Tap").doesNotContain("Kamala", "Secret Lane", "alpha.lk");
        assertThat(ai.inTransaction).isFalse();
        getAs(admin, "/api/maintenance/" + repair).andExpect(jsonPath("$.category").value("OTHER"))
                .andExpect(jsonPath("$.urgency").value("MEDIUM"))
                .andExpect(jsonPath("$.suggestion.category").value("PLUMBING"))
                .andExpect(jsonPath("$.suggestion.urgency").value("URGENT"));
        suggest(admin, repair).andExpect(status().isOk());
        assertThat(ai.calls).hasValue(1);

        answer(tenant, repair, " ").andExpect(status().isBadRequest());
        answer(tenant, repair, "Yes, a little").andExpect(jsonPath("$.suggestion.answer").value("Yes, a little"));
        answer(tenant, repair, "No").andExpect(status().isConflict());
    }

    @Test
    void reportsAreSavedWhenTheAiIsDownOrOff() throws Exception {
        ai.answer = null;
        long repair = report();
        suggest(tenant, repair).andExpect(status().isServiceUnavailable());
        getAs(tenant, "/api/maintenance/" + repair).andExpect(status().isOk())
                .andExpect(jsonPath("$.suggestion").isEmpty());
        ai.ready = false;
        getAs(tenant, "/api/ai/status").andExpect(jsonPath("$.ready").value(false));
        suggest(tenant, repair).andExpect(status().isServiceUnavailable());
        ask(tenant, "Can I leave?").andExpect(status().isServiceUnavailable());
        assertThat(ai.calls).hasValue(1);
    }

    @Test
    void anAnswerShowsTheRealWordsOfTheLease() throws Exception {
        ai.answer = new LeaseAnswer(true, "Tell your landlord one month before.", "clause-1",
                "must tell  the Landlord one month before leaving");
        ask(tenant, "How do I leave?").andExpect(jsonPath("$.answered").value(true))
                .andExpect(jsonPath("$.source").value("Clause 1"));
        assertThat(ai.sent.toString()).contains(CLAUSE, "Rs. 50,000", "How do I leave?").doesNotContain("Kamala");
        assertThat(ai.inTransaction).isFalse();
    }

    @Test
    void anAnswerThatTheLeaseDoesNotSupportIsNotShown() throws Exception {
        for (LeaseAnswer wrong : List.of(
                new LeaseAnswer(false, "", "", ""),
                new LeaseAnswer(true, "Two weeks is enough.", "clause-1", "two weeks before leaving"),
                new LeaseAnswer(true, "One month.", "clause-9", "one month before leaving"),
                new LeaseAnswer(true, "One month.", "clause-1", ""),
                new LeaseAnswer(true, "You would pay Rs. 600,000 in a year.", "clause-1", "one month before leaving"))) {
            ai.answer = wrong;
            ask(tenant, "How do I leave?").andExpect(status().isOk()).andExpect(jsonPath("$.answered").value(false))
                    .andExpect(jsonPath("$.answer").value(containsString("ask your landlord")))
                    .andExpect(jsonPath("$.quote").isEmpty());
        }
        ai.answer = new LeaseAnswer(true, "Your rent is Rs. 50,000.", "term-3", "Monthly rent: Rs. 50,000");
        ask(tenant, "What is my rent?").andExpect(jsonPath("$.answered").value(true))
                .andExpect(jsonPath("$.source").value("Lease terms"));
    }

    @Test
    void eachUserHasADailyLimit() throws Exception {
        ai.answer = new LeaseAnswer(false, "", "", "");
        ask(tenant, "First").andExpect(status().isOk());
        jdbc.update("update ai_usage set calls = 19");
        ask(tenant, "The 20th").andExpect(status().isOk());
        ask(tenant, "The 21st").andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.message").value(containsString("tomorrow")));
        assertThat(ai.calls).hasValue(2);
        jdbc.update("update ai_usage set used_on = date_sub(used_on, interval 1 day)");
        ask(tenant, "The next day").andExpect(status().isOk());
    }

    @Test
    void allUsersTogetherHaveADailyLimit() throws Exception {
        ai.answer = new LeaseAnswer(false, "", "", "");
        ask(tenant, "First").andExpect(status().isOk());
        // Another person used the rest of the 200 calls.
        jdbc.update("insert into ai_usage (company_id, user_id, feature, used_on, calls, created_at)"
                + " select company_id, id, 'LEASE_QUESTION', (select used_on from (select used_on from ai_usage) u), 199,"
                + " utc_timestamp(6) from users where role = 'COMPANY_ADMIN' limit 1");
        ask(tenant, "Too many").andExpect(status().isTooManyRequests());
        assertThat(ai.calls).hasValue(1);
    }

    @Test
    void oneUserCannotUseUpTheLimitOfEverybody() throws Exception {
        ai.answer = new LeaseAnswer(false, "", "", "");
        ask(tenant, "First").andExpect(status().isOk());
        jdbc.update("update ai_usage set calls = 20");
        for (int i = 0; i < 3; i++) {
            ask(tenant, "Again").andExpect(status().isTooManyRequests());
        }
        assertThat(jdbc.queryForObject("select calls from ai_usage", Integer.class)).isEqualTo(21);
    }

    @Test
    void askingTogetherSavesOneSuggestion() throws Exception {
        long repair = report();
        assertThat(together(() -> suggest(tenant, repair).andReturn().getResponse().getStatus()))
                .containsOnly(200);
        assertThat(jdbc.queryForObject("select count(*) from repair_suggestions", Integer.class)).isEqualTo(1);
    }

    private long report() throws Exception {
        return idOf(postAs(tenant, "/api/maintenance",
                "{\"unitId\":%d,\"title\":\"Tap\",\"description\":\"It leaks\"}".formatted(unit)));
    }

    private ResultActions suggest(MockHttpSession session, long repair) throws Exception {
        return postAs(session, "/api/ai/maintenance/" + repair + "/suggestion", null);
    }

    private ResultActions answer(MockHttpSession session, long repair, String text) throws Exception {
        return postAs(session, "/api/maintenance/" + repair + "/answer", "{\"answer\":\"%s\"}".formatted(text));
    }

    private ResultActions ask(MockHttpSession session, String question) throws Exception {
        return postAs(session, "/api/ai/lease-question",
                "{\"leaseId\":%d,\"question\":\"%s\"}".formatted(lease, question));
    }
}
