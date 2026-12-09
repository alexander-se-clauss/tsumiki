package dev.tsumiki.ticket;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.tsumiki.PersistenceTest;
import dev.tsumiki.TestData;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/** Runs without the test transaction, so each step commits; cleans up after itself. */
@PersistenceTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class TicketLockingTest {

    @Autowired
    TicketRepository tickets;

    @Autowired
    TestData data;

    @Autowired
    PlatformTransactionManager transactionManager;

    TransactionTemplate tx;
    long projectId;
    long userId;

    @BeforeEach
    void createProjectAndUser() {
        tx = new TransactionTemplate(transactionManager);
        projectId = tx.execute(s -> data.project("LOCK"));
        userId = tx.execute(s -> data.human("locker"));
    }

    @AfterEach
    void cleanUp() {
        tx.executeWithoutResult(s -> data.deleteProjectAndUsers(projectId, userId));
    }

    @Test
    void rejectsUpdateWithStaleVersion() {
        long ticketId = tx.execute(s -> data.ticket(projectId, TicketType.TASK, userId));
        TicketEntity first = tx.execute(s -> tickets.findById(ticketId).orElseThrow());
        TicketEntity second = tx.execute(s -> tickets.findById(ticketId).orElseThrow());

        first.setTitle("First");
        tx.executeWithoutResult(s -> tickets.save(first));
        second.setTitle("Second");

        assertThatThrownBy(() -> tx.executeWithoutResult(s -> tickets.save(second)))
                .isInstanceOf(ObjectOptimisticLockingFailureException.class);
        TicketEntity stored = tx.execute(s -> tickets.findById(ticketId).orElseThrow());
        assertThat(stored.getTitle()).isEqualTo("First");
        assertThat(stored.getVersion()).isOne();
    }
}
