import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.strathclyde.model.*;
import org.strathclyde.service.DepartureScheduler;
import org.strathclyde.service.EventLog;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

class DepartureSchedulerTest {

    @Test
    void dueReadyTransportDepartsAndItsBayIsReleased() throws InterruptedException {
        TransportRepository repository = new TransportRepository();
        EventLog eventLog = new EventLog();
        CountDownLatch departureRecorded = new CountDownLatch(1);
        eventLog.addListener(event -> {
            if (event.contains("TRANSPORT_DEPARTURE")) {
                departureRecorded.countDown();
            }
        });

        Transport transport = new Transport("T1", 100, 0, LocalDateTime.now().minusMinutes(1));
        DockingBay bay = new DockingBay("B1");
        bay.assignBay(transport); // WAITING -> DOCKED
        transport.setState(TransportState.SERVICING);
        transport.setState(TransportState.READY);
        repository.addTransport(transport);

        DepartureScheduler scheduler = new DepartureScheduler(repository, eventLog);
        try {
            scheduler.start();

            assertTrue(departureRecorded.await(3, TimeUnit.SECONDS),
                    "Expected scheduler to record a departure");
            assertEquals(TransportState.DEPARTED, transport.getState());
            assertNull(transport.getDockingBay());
            assertNull(bay.getAllocatedTransport());
            assertEquals(BayState.AVAILABLE, bay.getBayState());
            assertTrue(eventLog.getEvents().stream().anyMatch(e ->
                    e.contains("TRANSPORT_DEPARTURE") && e.contains("T1") && e.contains("B1")));
        } finally {
            scheduler.stop();
        }
    }

    @Test
    void dueReadyTransportWithoutBayStillDeparts() throws InterruptedException {
        TransportRepository repository = new TransportRepository();
        EventLog eventLog = new EventLog();
        CountDownLatch departureRecorded = new CountDownLatch(1);
        eventLog.addListener(event -> {
            if (event.contains("TRANSPORT_DEPARTURE")) {
                departureRecorded.countDown();
            }
        });

        Transport transport = new Transport("T2", 100, 0, LocalDateTime.now().minusMinutes(1));
        transport.setState(TransportState.DOCKED);
        transport.setState(TransportState.SERVICING);
        transport.setState(TransportState.READY);
        repository.addTransport(transport);

        DepartureScheduler scheduler = new DepartureScheduler(repository, eventLog);
        try {
            scheduler.start();

            assertTrue(departureRecorded.await(3, TimeUnit.SECONDS));
            assertEquals(TransportState.DEPARTED, transport.getState());
            assertNull(transport.getDockingBay());
            assertTrue(eventLog.getEvents().get(0).contains("No bay allocated"));
        } finally {
            scheduler.stop();
        }
    }

    @Test
    void futureDepartureIsNotProcessedImmediately() throws InterruptedException {
        TransportRepository repository = new TransportRepository();
        EventLog eventLog = new EventLog();
        Transport transport = new Transport("T3", 100, 0, LocalDateTime.now().plusHours(1));
        transport.setState(TransportState.DOCKED);
        transport.setState(TransportState.SERVICING);
        transport.setState(TransportState.READY);
        repository.addTransport(transport);

        DepartureScheduler scheduler = new DepartureScheduler(repository, eventLog);
        try {
            scheduler.start();
            Thread.sleep(250);

            assertEquals(TransportState.READY, transport.getState());
            assertTrue(eventLog.getEvents().isEmpty());
        } finally {
            scheduler.stop();
        }
    }


    //Test ID 22
    @RepeatedTest(50)
    void whenCheckDeparturesIsTriggered_thenTransportsStateCannotBeUpdatedDuringDeparture() throws ExecutionException, InterruptedException, TimeoutException {

        DockingBay dockingBay = new DockingBay("B1");

        TransportRepository transportRepository = new TransportRepository();
        Transport transport = new Transport("T1", 300, 100, LocalDateTime.now());
        dockingBay.assignBay(transport);
        transport.setState(TransportState.SERVICING);
        transport.setState(TransportState.READY);
        transportRepository.addTransport(transport);
        EventLog eventLog = new EventLog();
        DepartureScheduler departureScheduler = new DepartureScheduler(transportRepository, eventLog);
        int numberOfThreads = 2;
        ExecutorService executor = Executors.newFixedThreadPool(numberOfThreads);
        CountDownLatch countDownLatch = new CountDownLatch(1);
        CountDownLatch countDownLatch2 = new CountDownLatch(1);
        List<Future<Object>> futures = new ArrayList<>();
        List<Future<Object>> futures2 = new ArrayList<>();
        LocalDateTime localDateTime;

        localDateTime = LocalDateTime.now();
        futures.add(executor.submit(() -> {
            countDownLatch.await();
            countDownLatch2.countDown();
            try {
                departureScheduler.start();
            } catch (Exception e) {
                System.out.println("THREAD 1: " + e.getMessage());
            }

            return null;
        }));

        futures2.add(executor.submit(() -> {
            countDownLatch2.await();
            Thread.sleep(100);
            transport.setScheduledDeparture(LocalDateTime.now().plusHours(1));
            return null;
        }));
        countDownLatch.countDown();


        for (Future<Object> future : futures) {
            future.get(3, TimeUnit.SECONDS);
        }
        for (Future<Object> future : futures2) {
            future.get(3, TimeUnit.SECONDS);
        }


        assertSame(TransportState.DEPARTED, transport.getState());
        assertNull(dockingBay.getTransport());
        assertNull(transport.getDockingBay());
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm");
        assertTrue(eventLog.getEvents().stream().anyMatch(e ->
                e.contains("TRANSPORT_DEPARTURE") && e.contains("T1") && e.contains("B1") && e.contains(localDateTime.format(formatter))));

        executor.shutdown();
    }


}

