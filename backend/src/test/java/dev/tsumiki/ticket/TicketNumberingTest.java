package dev.tsumiki.ticket;

import static org.assertj.core.api.Assertions.assertThat;

import dev.tsumiki.IntegrationTest;
import dev.tsumiki.TestData;
import dev.tsumiki.common.Actor;
import dev.tsumiki.common.UserType;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** Runs without a test transaction, so creations commit concurrently; cleans up after itself. */
@IntegrationTest
class TicketNumberingTest {

    @Autowired
    TicketService ticketService;

    @Autowired
    TestData data;

    @Autowired
    PlatformTransactionManager transactionManager;

    long projectId;
    long userId;

    @AfterEach
    void cleanUp() {
        new TransactionTemplate(transactionManager).executeWithoutResult(s -> data.deleteProjectAndUsers(projectId, userId));
    }

    @Test
    void parallelCreationYieldsSequentialKeysWithoutDuplicatesOrGaps() throws Exception {
        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        projectId = tx.execute(s -> data.project("RACE"));
        userId = tx.execute(s -> data.human("racer"));
        tx.executeWithoutResult(s -> data.member(projectId, userId));
        Actor actor = new Actor(userId, "racer", UserType.HUMAN, false);
        Callable<String> create = () -> ticketService.create(actor, "RACE",
                new CreateTicketCommand(TicketType.TASK, "Task", null, null, null, null, null, null)).key();

        List<String> keys;
        try (ExecutorService executor = Executors.newFixedThreadPool(8)) {
            List<Future<String>> futures = executor.invokeAll(IntStream.range(0, 40).mapToObj(i -> create).toList());
            keys = futures.stream().map(TicketNumberingTest::get).toList();
        }

        assertThat(keys).containsExactlyInAnyOrderElementsOf(
                IntStream.rangeClosed(1, 40).mapToObj(n -> "RACE-" + n).toList());
    }

    private static String get(Future<String> future) {
        try {
            return future.get();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
