import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.strathclyde.model.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

class DockingBayTest {

    TransportRepository transportRepository = new TransportRepository();
    private final LocalDateTime departure =
            LocalDateTime.parse("2026-11-28T10:00");

    //Checks that a docking bay is created with the correct starting values.
    @Test
    void createDockingBaySuccessfully() {
        DockingBay bay = new DockingBay("B1");

        assertEquals("B1", bay.getId());
        Assertions.assertEquals(BayState.AVAILABLE, bay.getState());
        assertNull(bay.getAllocatedTransport());
    }

    //Checks that a docking bay cannot be created without a valid ID.
    @Test
    void createDockingBayWithInvalidId() {
        try {
            new DockingBay("");
            fail("Expected IllegalArgumentException");
        } catch (IllegalArgumentException e) {
            assertEquals("Docking bay id is required", e.getMessage());
        }
    }

    //Checks that a transport can be successfully assigned to an available bay.
    @Test
    void assignTransportSuccessfully() {
        DockingBay bay = new DockingBay("B1");
        Transport transport = new Transport("T1", 100, 0, departure);

        bay.assignBay(transport);

        assertEquals(BayState.OCCUPIED, bay.getState());
        assertEquals(transport, bay.getAllocatedTransport());
        assertEquals(bay, transport.getDockingBay());
        Assertions.assertEquals(TransportState.DOCKED, transport.getState());
    }

    //Checks that a transport cannot be assigned when the bay is already occupied.
    @Test
    void assignTransportWhenBayIsAlreadyOccupied() {
        DockingBay bay = new DockingBay("B1");

        Transport firstTransport = new Transport("T1", 100, 0, departure);
        Transport secondTransport = new Transport("T2", 100, 0, departure);

        bay.assignBay(firstTransport);

        try {
            bay.assignBay(secondTransport);
            fail("Expected IllegalArgumentException");
        } catch (IllegalArgumentException e) {
            assertEquals("Bay B1 is not available", e.getMessage());
        }

        assertEquals(firstTransport, bay.getAllocatedTransport());
    }

    //Checks that a transport can be released from its docking bay.
    @Test
    void releaseTransportSuccessfully() {
        DockingBay bay = new DockingBay("B1");
        Transport transport = new Transport("T1", 100, 0, departure);

        bay.assignBay(transport);
        bay.releaseBay(transport);

        assertEquals(BayState.AVAILABLE, bay.getState());
        assertNull(bay.getAllocatedTransport());
        assertNull(transport.getDockingBay());
    }

    //Checks that two occupied docking bays can exchange their transports.
    @Test
    void exchangeTransportsSuccessfully() {
        DockingBay firstBay = new DockingBay("B1");
        DockingBay secondBay = new DockingBay("B2");

        Transport firstTransport = new Transport("T1", 100, 0, departure);
        Transport secondTransport = new Transport("T2", 100, 0, departure);

        firstBay.assignBay(firstTransport);
        secondBay.assignBay(secondTransport);

        firstBay.exchangeBay(secondBay);

        assertEquals(secondTransport, firstBay.getAllocatedTransport());
        assertEquals(firstTransport, secondBay.getAllocatedTransport());

        assertEquals(secondBay, firstTransport.getDockingBay());
        assertEquals(firstBay, secondTransport.getDockingBay());

        assertEquals(BayState.OCCUPIED, firstBay.getState());
        assertEquals(BayState.OCCUPIED, secondBay.getState());
    }

    //Checks that an available docking bay can be closed and reopened.
    @Test
    void closeAndOpenBaySuccessfully() {
        DockingBay bay = new DockingBay("B1");

        bay.closeBay();

        assertEquals(BayState.CLOSED, bay.getState());

        bay.openBay();

        assertEquals(BayState.AVAILABLE, bay.getState());
    }

    //checks teh transports status
    //thread yields after AVALIABLE check
    //another thread tries to update the transports state to WAITING
    //without synchonized teh state changes and become waiting causing an exception to be thrown
    //with synchonized, the transport is locked meaning the state does not change idway trhough execution, allowing the transport to be assigned to the bay

    //Test ID 10
    @RepeatedTest(80)
    void whenThreadAssignsBay_thenOtherThreadsCannotAssignTransportToSameBay() throws InterruptedException, ExecutionException, TimeoutException {

        int numberOfThreads = 100;
        List<Transport> transports = new ArrayList<>();
        for (int i = 0; i < numberOfThreads; i++) {
            transports.add(transportRepository.createTransport(300, LocalDateTime.now()));
        }

        DockingBay dockingBay = new DockingBay("ID 1");

        ExecutorService executor = Executors.newFixedThreadPool(numberOfThreads);
        CountDownLatch countDownLatch = new CountDownLatch(1);
        List<Future<Boolean>> futures = new ArrayList<>();

        for (Transport transport : transports) {
            futures.add(executor.submit(() ->
            {
                try {
                    countDownLatch.await();
                    dockingBay.assignBay(transport);
                    return true;
                } catch (InterruptedException e) {
                    return false;
                }
            }));
        }

        countDownLatch.countDown();

        int numberOfTimesATransportWasAssignedToTheSameBay = 0;
        for (Future<Boolean> future : futures) {
            try {
                if (future.get(3, TimeUnit.SECONDS)) {
                    numberOfTimesATransportWasAssignedToTheSameBay++;
                }
            } catch (ExecutionException e) {
                System.out.println("Thread cannot assign a transport to a bay that is locked: " + e.getMessage());
            }
        }

        executor.shutdown();
        Transport theAssignedTransport = dockingBay.getTransport();

        assertEquals(1, numberOfTimesATransportWasAssignedToTheSameBay);
        assertEquals(dockingBay.getTransport(), theAssignedTransport);
        for (Transport transport : transports) {
            if (!Objects.equals(transport.getId(), theAssignedTransport.getId())) {
                assertNull(transport.getDockingBay());
            }
        }
    }


    //a test which tries to assign a single transport to multiple bays. Should result in the transport only being assigned to one bay, with the other bays having no transport in them
    //Test ID 11
    @RepeatedTest(80)
    void whenThreadAssignsATransportToMultipleBays_thenOtherThreadsCannotAssignTransportToSameBay() throws InterruptedException, ExecutionException, TimeoutException {

        int numberOfThreads = 100;
        List<DockingBay> dockingBays = new ArrayList<>();
        for (int i = 0; i < numberOfThreads; i++) {
            dockingBays.add(new DockingBay("ID " + i));
        }

        Transport transport = transportRepository.createTransport(300, LocalDateTime.now());

        ExecutorService executor = Executors.newFixedThreadPool(numberOfThreads);
        CountDownLatch countDownLatch = new CountDownLatch(1);
        List<Future<Boolean>> futures = new ArrayList<>();

        for (DockingBay dockingBay : dockingBays) {
            futures.add(executor.submit(() ->
            {
                try {
                    countDownLatch.await();
                    dockingBay.assignBay(transport);
                    return true;
                } catch (InterruptedException e) {
                    return false;
                }
            }));
        }

        countDownLatch.countDown();

        int numberOfTimesADockingBayWasAssignedToTheSameTransport = 0;
        for (Future<Boolean> future : futures) {
            try {
                if (future.get(3, TimeUnit.SECONDS)) {
                    numberOfTimesADockingBayWasAssignedToTheSameTransport++;
                }
            } catch (ExecutionException e) {
                System.out.println("Thread cannot assign a docking bay to a transport that is locked: " + e.getMessage());
            }
        }

        executor.shutdown();
        DockingBay theAssignedDockingBay = transport.getDockingBay();

        assertEquals(1, numberOfTimesADockingBayWasAssignedToTheSameTransport);
        assertEquals(theAssignedDockingBay, transport.getDockingBay());
        for (DockingBay dockingBay : dockingBays) {
            if (!Objects.equals(dockingBay.getId(), theAssignedDockingBay.getId())) {
                assertNull(dockingBay.getTransport());
            }
        }
    }


    //now replicate the above 2 tests but for releaseBay

    //Test ID 12
    @RepeatedTest(30)
    void whenThreadAssignsBayAndReleasesBay_thenBayIsAssignedTransportAndReleasedWithoutDeadLock() throws InterruptedException, ExecutionException, TimeoutException {

        DockingBay dockingBay = new DockingBay("Bay 1");
        int numberOfThreads = 100;
        List<Transport> transports = new ArrayList<>();
        for (int i = 0; i < numberOfThreads; i++) {
            transports.add(transportRepository.createTransport(300, LocalDateTime.now()));
        }

        ExecutorService executor = Executors.newFixedThreadPool(numberOfThreads);
        CountDownLatch countDownLatch = new CountDownLatch(1);
        List<Future<Boolean>> futures = new ArrayList<>();

        for (Transport transport : transports) {
            futures.add(executor.submit(() -> {
                countDownLatch.await();
                try {
                    dockingBay.assignBay(transport);
                } catch (IllegalArgumentException rejected) {
                    return false;
                }
                dockingBay.releaseBay(transport);
                return true;
            }));
        }

        countDownLatch.countDown();
        int numberOfTransportsAssignedToABay = 0;
        for (Future<Boolean> future : futures) {
            if (future.get(3, TimeUnit.SECONDS)) numberOfTransportsAssignedToABay++;
        }
        executor.shutdownNow();


        assertTrue(numberOfTransportsAssignedToABay >= 1);
        assertNull(dockingBay.getTransport());
        assertEquals(BayState.AVAILABLE, dockingBay.getState());
        for (Transport transport : transports) {
            assertNull(transport.getDockingBay());
        }
    }

    //Test ID 13
    @RepeatedTest(80)
    void whenThreadsExchangeAndReleaseBays_thenTransportsShouldBeExchangedAndReleased() throws InterruptedException, ExecutionException, TimeoutException {

        int numberOfThreads = 200;
        DockingBay dockingBay = new DockingBay("Bay 1");
        DockingBay dockingBay2 = new DockingBay("Bay 2");
        Transport transport1 = transportRepository.createTransport(300, LocalDateTime.now());
        Transport transport2 = transportRepository.createTransport(300, LocalDateTime.now());

        dockingBay.assignBay(transport1);
        dockingBay2.assignBay(transport2);


        ExecutorService executor = Executors.newFixedThreadPool(numberOfThreads);
        CountDownLatch countDownLatch = new CountDownLatch(1);
        List<Future<Boolean>> futures = new ArrayList<>();
        List<Future<Boolean>> futures2 = new ArrayList<>();

        for (int i = 0; i < 100; i++) {

            futures.add(executor.submit(() ->
                    {
                        countDownLatch.await();
                        try {
                            dockingBay.exchangeBay(dockingBay2);
                        } catch (IllegalArgumentException rejected) {
                            return false;
                        }
                        return true;
                    }
            ));
        }

        for (int i = 0; i < 100; i++) {
            futures2.add(executor.submit(() ->
                    {
                        countDownLatch.await();
                        return dockingBay2.releaseBay(transport1);
                    }
            ));
        }

        countDownLatch.countDown();

        int numberOfSuccessfullBayExchanges = 0;
        for (Future<Boolean> future : futures) {
            if (future.get(3, TimeUnit.SECONDS)) {
                numberOfSuccessfullBayExchanges++;
            }
        }

        int numberOfSuccessfullReleases = 0;
        for (Future<Boolean> future : futures2) {
            if (future.get(3, TimeUnit.SECONDS)) {
                numberOfSuccessfullReleases++;
            }
        }

        assertTrue(numberOfSuccessfullBayExchanges >= 1);
        assertTrue(numberOfSuccessfullReleases <= 1);

        if (numberOfSuccessfullReleases == 1) {
            assertNull(transport1.getDockingBay());
            assertEquals(BayState.AVAILABLE, dockingBay2.getBayState());
            assertNull(dockingBay2.getTransport());
            assertSame(transport2, dockingBay.getTransport());
        }

        Transport transport = dockingBay.getTransport();
        if (transport.getDockingBay() != null) {
            assertEquals(BayState.OCCUPIED, dockingBay.getBayState());
            assertSame(dockingBay, transport.getDockingBay());
        } else {
            assertEquals(BayState.AVAILABLE, dockingBay.getBayState());
        }
    }


    //Test ID 14
    @RepeatedTest(50)
    void whenDockingBayIsClosed_thenDockingBayHasNoAllocatedTransport() throws InterruptedException, ExecutionException, TimeoutException {

        int numberOfThreads = 2000;
        DockingBay dockingBay = new DockingBay("Bay 1");
        Transport transport = new Transport("T1", 300, 100, LocalDateTime.now());


        ExecutorService executor = Executors.newFixedThreadPool(numberOfThreads);
        CountDownLatch countDownLatch = new CountDownLatch(1);
        CountDownLatch countDownLatch2 = new CountDownLatch(1);
        List<Future<Boolean>> futures = new ArrayList<>();

        for (int i = 0; i < 1000; i++) {
        }
        futures.add(executor.submit(() ->
                {
                    countDownLatch.await();
                    dockingBay.closeBay();
                    return null;
                }
        ));

        for (int i = 0; i < 1000; i++) {
        }
        futures.add(executor.submit(() ->
                {
                    countDownLatch2.await();
                    dockingBay.assignBay(transport);
                    return null;
                }
        ));

        countDownLatch.countDown();
        Thread.sleep(60);
        countDownLatch2.countDown();

        for (Future<Boolean> future : futures) {
            try {
                future.get(3, TimeUnit.SECONDS);
            } catch (InterruptedException | ExecutionException | TimeoutException e) {
                System.out.println(e.getMessage());
            }
        }

        assertEquals(BayState.CLOSED, dockingBay.getBayState());
        assertNull(dockingBay.getTransport());
        assertNull(transport.getDockingBay());
    }


    //Test ID 17
    @RepeatedTest(50)
    void whenThreadsOpenAndAssignTransportToTheSameBay_thenBayOpensAndMayBeAssignedATransport() throws InterruptedException, ExecutionException, TimeoutException {

        int numberOfThreads = 100;
        DockingBay dockingBay = new DockingBay("Bay 1");
        dockingBay.closeBay();
        Transport transport = new Transport("T1", 300, 100, LocalDateTime.now());


        ExecutorService executor = Executors.newFixedThreadPool(numberOfThreads);
        CountDownLatch countDownLatch = new CountDownLatch(1);
        List<Future<Boolean>> futures = new ArrayList<>();
        List<Future<Boolean>> futures2 = new ArrayList<>();

        for (int i = 0; i < 50; i++) {
            futures.add(executor.submit(() ->
                    {
                        countDownLatch.await();
                        try {
                            dockingBay.openBay();
                            return true;
                        } catch (IllegalArgumentException e) {
                            return false;
                        }
                    }
            ));

            futures2.add(executor.submit(() ->
                    {
                        countDownLatch.await();
                        try {
                            dockingBay.assignBay(transport);
                            return true;
                        } catch (IllegalArgumentException e) {
                            return false;
                        }
                    }
            ));
        }


        countDownLatch.countDown();


        int numberOfTimesBaySucessfullyOpened = 0;
        int numberOfTimesBaySucessfullyAssignedTransport = 0;

        for (Future<Boolean> future : futures) {
            if (future.get(3, TimeUnit.SECONDS)) {
                numberOfTimesBaySucessfullyOpened++;
            }
        }
        for (Future<Boolean> future : futures2) {
            if (future.get(3, TimeUnit.SECONDS)) {
                numberOfTimesBaySucessfullyAssignedTransport++;
            }
        }

        assertEquals(1, numberOfTimesBaySucessfullyOpened);
        assertTrue(numberOfTimesBaySucessfullyAssignedTransport <= 1);

        if (numberOfTimesBaySucessfullyAssignedTransport == 1) {
            assertSame(BayState.OCCUPIED, dockingBay.getBayState());
            assertSame(transport, dockingBay.getTransport());

        } else {
            assertSame(BayState.AVAILABLE, dockingBay.getBayState());
            assertNull(dockingBay.getTransport());
        }
    }


    //Test ID 18
    @RepeatedTest(50)
    void whenThreadsRestoreTransportAndCloseBay_thenBayIsClosedAndTransportMayBeRestored() throws InterruptedException, ExecutionException, TimeoutException {

        int numberOfThreads = 2;
        DockingBay dockingBay = new DockingBay("Bay 1");
        Transport transport = new Transport("T1", 300, 100, LocalDateTime.now());


        ExecutorService executor = Executors.newFixedThreadPool(numberOfThreads);
        CountDownLatch countDownLatch = new CountDownLatch(1);
        List<Future<Boolean>> futures = new ArrayList<>();
        List<Future<Boolean>> futures2 = new ArrayList<>();

        futures2.add(executor.submit(() ->
                {
                    countDownLatch.await();
                    try {
                        dockingBay.closeBay();
                        return true;
                    } catch (IllegalArgumentException e) {
                        return false;
                    }
                }
        ));

        futures.add(executor.submit(() ->
                {
                    countDownLatch.await();
                    try {
                        dockingBay.restoreTransport(transport);
                        return true;
                    } catch (IllegalArgumentException e) {
                        return false;
                    }
                }
        ));

        countDownLatch.countDown();


        int numberOfTimesTransportWasRestored = 0;
        int numberOfTimesBayWasClosed = 0;

        for (Future<Boolean> future : futures) {
            if (future.get(3, TimeUnit.SECONDS)) {
                numberOfTimesTransportWasRestored++;
            }
        }
        for (Future<Boolean> future : futures2) {
            if (future.get(3, TimeUnit.SECONDS)) {
                numberOfTimesBayWasClosed++;
            }
        }
        executor.shutdown();
        assertEquals(1, numberOfTimesTransportWasRestored);
        assertTrue(numberOfTimesBayWasClosed <= 1);
        assertSame(BayState.OCCUPIED, dockingBay.getBayState());
        assertSame(transport, dockingBay.getTransport());
        assertSame(dockingBay, transport.getDockingBay());
    }
}
