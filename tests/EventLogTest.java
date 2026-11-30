import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.strathclyde.common.ServerResponse;
import org.strathclyde.controller.PortController;
import org.strathclyde.model.TransportRepository;
import org.strathclyde.service.EventLog;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

public class EventLogTest {

    @Test
    void testRecordEvent() {
        EventLog eventLog = new EventLog();

        eventLog.recordEvent(
                "TRANSPORT_DEPARTURE",
                "T1",
                "B1",
                "Transport departed successfully"
        );

        List<String> events = eventLog.getEvents();

        assertEquals(1, events.size());
        assertTrue(events.get(0).contains("TRANSPORT_DEPARTURE"));
        assertTrue(events.get(0).contains("T1"));
        assertTrue(events.get(0).contains("B1"));
        assertTrue(events.get(0).contains("Transport departed successfully"));
    }

    @Test
    void testMultipleEventsAreRecorded() {
        EventLog eventLog = new EventLog();

        eventLog.recordEvent("ARRIVAL", "T1", "B1", "Arrived");
        eventLog.recordEvent("DEPARTURE", "T2", "B2", "Departed");

        assertEquals(2, eventLog.getEvents().size());
    }

    @Test
    void testListenerReceivesEvent() {
        EventLog eventLog = new EventLog();
        AtomicReference<String> receivedEvent = new AtomicReference<>();

        eventLog.addListener(receivedEvent::set);

        eventLog.recordEvent("ARRIVAL", "T1", "B1", "Arrived");

        assertNotNull(receivedEvent.get());
        assertTrue(receivedEvent.get().contains("ARRIVAL"));
    }

    @Test
    void testGetEventsReturnsUnmodifiableList() {
        EventLog eventLog = new EventLog();

        eventLog.recordEvent("ARRIVAL", "T1", "B1", "Arrived");

        List<String> events = eventLog.getEvents();

        assertThrows(
                UnsupportedOperationException.class,
                () -> events.add("Fake event")
        );
    }

    @Test
    void testEmptyEventLog() {
        EventLog eventLog = new EventLog();

        assertTrue(eventLog.getEvents().isEmpty());
    }


    //Test ID 23
    @RepeatedTest(50)
    void whenManyEventsAreRecordedAtTheSameTime_everyEventShouldBeRecordedToTheEventLog() throws ExecutionException, InterruptedException, TimeoutException {

        EventLog eventLog = new EventLog();
        PortController portController = new PortController(eventLog, new TransportRepository());
        int numberOfThreads = 100;
        ExecutorService executor = Executors.newFixedThreadPool(numberOfThreads);
        CountDownLatch countDownLatch = new CountDownLatch(1);
        List<Future<Object>> futures = new ArrayList<>();

        for (int i = 0; i < numberOfThreads; i++) {

            futures.add(executor.submit(() -> {
                countDownLatch.await();
                eventLog.recordEvent("ARRIVAL", "T1", "B1", "Test_event");
                ServerResponse responseWithAllEventMessages = portController.viewEventLog();
                String eventMessages = responseWithAllEventMessages.getMessage();
                assertTrue(eventMessages.lines().filter(events -> !events.isBlank()).filter(events -> !events.contains("--- EVENT LOG ---")).allMatch(eventMessage -> eventMessage.contains("Test_event")));
                return null;
            }));
        }

        countDownLatch.countDown();

        for (Future<Object> future : futures) {
            future.get(3, TimeUnit.SECONDS);
        }

        assertEquals(100, eventLog.getEvents().size());
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm");
        for (int i = 0; i < numberOfThreads; i++) {
            assertTrue(eventLog.getEvents().stream().anyMatch(e ->
                    e.contains("Test_event") && e.contains("T1") && e.contains("B1") && e.contains(LocalDateTime.now().format(formatter))));
        }

        executor.shutdown();
    }


}