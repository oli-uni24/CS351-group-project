import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.RepeatedTest;
import org.strathclyde.model.Transport;
import org.strathclyde.model.TransportRepository;
import org.strathclyde.model.TransportState;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

public class TransportTest {

    TransportRepository transportRepository = new TransportRepository();
    private final LocalDateTime departure =
            LocalDateTime.parse("2026-11-28T10:00");

    //Test ID
//    @RepeatedTest(100)
//    void whenSetStateIsCalled_thenStateIsSetCorrectly() throws ExecutionException, InterruptedException, TimeoutException {       //come back to this test if there is time
//        Transport transport = transportRepository.createTransport(300, LocalDateTime.now());
//        int numberOfThreads = 100;
//        ExecutorService executor = Executors.newFixedThreadPool(numberOfThreads);
//        CountDownLatch countDownLatch = new CountDownLatch(1);
//        List<Future<Transport>> correctStateChangeFutures = new ArrayList<>();
//        boolean wasInterrupted = false;
//
//        for (int i = 0; i < numberOfThreads; i++) {
//            try {
//
//                correctStateChangeFutures.add(executor.submit(() ->
//                {
//
//
//                    countDownLatch.await();
//                    transport.setState(TransportState.DOCKED);
//                    return null;
//
//
//                }));
//            }   catch (Exception e) {
//                wasInterrupted = true;
//            }
//        }
//
//        List<Future<Transport>> incorrectStateChangeFutures = new ArrayList<>();
//        for (int i = 0; i < numberOfThreads; i++) {
//            incorrectStateChangeFutures.add(executor.submit(() ->
//            {
//                countDownLatch.await();
//                transport.setState(TransportState.SERVICING);
//                return null;
//            }));
//        }
//        countDownLatch.countDown();
//
//        for (Future<Transport> future : correctStateChangeFutures) {
//            future.get(3, TimeUnit.SECONDS);
//        }
//        for (Future<Transport> future : incorrectStateChangeFutures) {

    /// /            assertThrows(ExecutionException.class, () -> future.get(3, TimeUnit.SECONDS));
//            assertTrue(wasInterrupted);
//        }
//        executor.shutdown();
//        assertEquals(TransportState.SERVICING, transport.getState());
//    }


    //Test ID 5
    @Test
    public void whenEachUserThreadUpdatesState_thenAllThreadAreAwareOfTheTransportsLatestState() throws ExecutionException, InterruptedException, TimeoutException {
        Transport transport = transportRepository.createTransport(300, LocalDateTime.now());
        int numberOfThreads = 20;
        ExecutorService executor = Executors.newFixedThreadPool(numberOfThreads);
        CountDownLatch countDownLatch = new CountDownLatch(1);
        CountDownLatch countDownLatch2 = new CountDownLatch(10);
        CountDownLatch countDownLatch3 = new CountDownLatch(10);
        List<Future<TransportState>> dockedFutures = new ArrayList<>();
        List<Future<TransportState>> servicingFutures = new ArrayList<>();

        for (int i = 0; i < 10; i++) {
            dockedFutures.add(executor.submit(() ->
            {
                countDownLatch.await();
                transport.setState(TransportState.DOCKED);
                countDownLatch3.countDown();
                countDownLatch2.await();
                return transport.getState();
            }));
        }
        for (int i = 0; i < 10; i++) {
            servicingFutures.add(executor.submit(() ->
            {
                countDownLatch3.await();
                transport.setState(TransportState.SERVICING);
                countDownLatch2.countDown();
                return null;
            }));
        }
        countDownLatch.countDown();

        for (Future<TransportState> future : servicingFutures) {
            future.get(3, TimeUnit.SECONDS);
        }
        for (Future<TransportState> future : dockedFutures) {
            assertEquals(TransportState.SERVICING, future.get(3, TimeUnit.SECONDS));
        }
        executor.shutdown();
    }

    //Test ID 6
    @RepeatedTest(10)
    void whenMultipleThreadsUpdateTransportState_thenStateTransitionsAreCorrectlyChangedOrRejected() throws Exception {
        Transport transport = transportRepository.createTransport(300, LocalDateTime.now());

        int numberOfThreads = 1000;
        ExecutorService executor = Executors.newFixedThreadPool(numberOfThreads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Boolean>> futures = new ArrayList<>();
        Map<TransportState, Integer> transportStates = new ConcurrentSkipListMap<>();
        transportStates.put(TransportState.DOCKED, 0);
        transportStates.put(TransportState.SERVICING, 1);
        transportStates.put(TransportState.READY, 2);
        transportStates.put(TransportState.DEPARTED, 3);

        for (int i = 0; i < numberOfThreads; i++) {
            futures.add(executor.submit(() -> {
                start.await();
                int theLastTransportStatePosition = -1;
                for (TransportState currentState : transportStates.keySet()) {
                    try {
                        transport.setState(currentState);
                    } catch (IllegalArgumentException expected) {
                    }
                    int theCurrentTransportStatePosition = transportStates.get(transport.getState());
                    if (theCurrentTransportStatePosition < theLastTransportStatePosition) {
                        return false;
                    }
                    theLastTransportStatePosition = theCurrentTransportStatePosition;
                }
                return true;
            }));
        }

        start.countDown();
        for (Future<Boolean> f : futures) {
            assertTrue(f.get(3, TimeUnit.SECONDS), "A thread tried to put the transport into an unacceptable state");
        }
        assertEquals(TransportState.DEPARTED, transport.getState());
    }


    //Test ID 7
    @Test
    public void whenThreadCallGetState_thenLatestStateIsReturned() throws InterruptedException {
        Transport transport = transportRepository.createTransport(300, LocalDateTime.now());
        ExecutorService executor = Executors.newSingleThreadScheduledExecutor();

        Thread thread = new Thread(() -> {
            while (transport.getState() == TransportState.WAITING) {
                //do nothing
            }
        });

        thread.start();
        Thread.sleep(500);
        transport.setState(TransportState.DOCKED);

        thread.join(700);
        assertSame(TransportState.DOCKED, transport.getState());
        assertFalse(thread.isAlive());
        executor.shutdown();
    }


    //Test ID 7
    @Test
    public void whenThreadCallSetDockingBay_thenDockingBayIsSet() throws InterruptedException {
        Transport transport = transportRepository.createTransport(300, LocalDateTime.now());
        ExecutorService executor = Executors.newSingleThreadScheduledExecutor();

        Thread thread = new Thread(() -> {
            while (transport.getState() == TransportState.WAITING) {
                //do nothing
            }
        });

        thread.start();
        Thread.sleep(500);
        transport.setState(TransportState.DOCKED);

        thread.join(700);
        assertSame(TransportState.DOCKED, transport.getState());
        assertFalse(thread.isAlive());
        executor.shutdown();
    }


    //NOTE - im skipping testing the basic synchronized setters and getters. I will come back to these if there is time but for now I will be testing the more complicated threading logic

    //Test ID 8
    @RepeatedTest(80)
    void whenMultipleThreadsAddCargo_thenTotalCargoIsAdded() throws ExecutionException, InterruptedException, TimeoutException {
        Transport transport = transportRepository.createTransport(300, LocalDateTime.now());
        transport.setState(TransportState.DOCKED);
        ExecutorService executor = Executors.newFixedThreadPool(10);
        CountDownLatch countDownLatch = new CountDownLatch(1);
        List<Future<Integer>> futures = new ArrayList<>();
        int quantityOfCargoToBeAdded = 10;

        for (int i = 0; i < 10; i++) {
            futures.add(
                    executor.submit(() -> {
                        countDownLatch.await();
                        return transport.addCargo(quantityOfCargoToBeAdded);
                    }));
        }
        countDownLatch.countDown();

        for (Future<Integer> future : futures) {
            future.get(3, TimeUnit.SECONDS);
        }
        executor.shutdown();
        assertEquals(100, transport.getCurrentCargo());


    }

    //Test ID 9
    @RepeatedTest(80)
    void whenMultipleThreadsRemoveCargo_thenTotalCargoIsCorrectlyRemoved() throws ExecutionException, InterruptedException, TimeoutException {
        Transport transport = transportRepository.createTransport(300, LocalDateTime.now());
        transport.setState(TransportState.DOCKED);
        transport.addCargo(200);
        ExecutorService executor = Executors.newFixedThreadPool(10);
        CountDownLatch countDownLatch = new CountDownLatch(1);
        List<Future<Integer>> futures = new ArrayList<>();
        int quantityOfCargoToBeRemoved = 10;

        for (int i = 0; i < 10; i++) {
            futures.add(
                    executor.submit(() -> {
                        countDownLatch.await();
                        return transport.removeCargo(quantityOfCargoToBeRemoved);
                    }));
        }
        countDownLatch.countDown();

        for (Future<Integer> future : futures) {
            future.get(3, TimeUnit.SECONDS);
        }
        executor.shutdown();
        assertEquals(100, transport.getCurrentCargo());


    }

    //Checks that a transport is created with the correct starting values.
    @Test
    void createTransportSuccessfully() {
        Transport transport = new Transport("T1", 100, 20, departure);

        assertEquals("T1", transport.getId());
        assertEquals(100, transport.getMaxCapacity());
        assertEquals(20, transport.getCurrentCargo());
        assertEquals(departure, transport.getScheduledDeparture());
        assertEquals(TransportState.WAITING, transport.getState());
    }

    //Checks that a transport cannot be created without a valid ID.
    @Test
    void createTransportWithInvalidId() {
        try {
            new Transport("", 100, 0, departure);
            fail("Expected IllegalArgumentException");
        } catch (IllegalArgumentException e) {
            assertEquals("Transport id is required", e.getMessage());
        }
    }

    //Checks that a transport cannot have negative capacity.
    @Test
    void createTransportWithNegativeCapacity() {
        try {
            new Transport("T1", -10, 0, departure);
            fail("Expected IllegalArgumentException");
        } catch (IllegalArgumentException e) {
            assertEquals("Max capacity cannot be negative", e.getMessage());
        }
    }

    //Checks that cargo can only be added when the transport is in a valid state.
    @Test
    void addCargoSuccessfully() {
        Transport transport = new Transport("T1", 100, 20, departure);
        transport.setState(TransportState.DOCKED);

        int result = transport.addCargo(30);

        assertEquals(50, result);
        assertEquals(50, transport.getCurrentCargo());
    }

    //Checks that cargo cannot exceed the transport's maximum capacity.
    @Test
    void addCargoBeyondCapacity() {
        Transport transport = new Transport("T1", 100, 90, departure);
        transport.setState(TransportState.DOCKED);

        try {
            transport.addCargo(20);
            fail("Expected IllegalArgumentException");
        } catch (IllegalArgumentException e) {
            assertEquals("Not enough capacity on T1", e.getMessage());
        }
    }

    //Checks that cargo can be removed successfully.
    @Test
    void removeCargoSuccessfully() {
        Transport transport = new Transport("T1", 100, 50, departure);
        transport.setState(TransportState.DOCKED);

        int result = transport.removeCargo(20);

        assertEquals(30, result);
        assertEquals(30, transport.getCurrentCargo());
    }

    //Checks that cargo cannot be removed when there isn't enough available.
    @Test
    void removeMoreCargoThanAvailable() {
        Transport transport = new Transport("T1", 100, 20, departure);
        transport.setState(TransportState.DOCKED);

        try {
            transport.removeCargo(30);
            fail("Expected IllegalArgumentException");
        } catch (IllegalArgumentException e) {
            assertEquals("Not enough cargo on T1", e.getMessage());
        }
    }

    //Checks that invalid state transitions are rejected.
    @Test
    void rejectInvalidStateTransition() {
        Transport transport = new Transport("T1", 100, 0, departure);

        try {
            transport.setState(TransportState.READY);
            fail("Expected IllegalArgumentException");
        } catch (IllegalArgumentException e) {
            assertEquals(
                    "Invalid transport state transition from WAITING to READY",
                    e.getMessage()
            );
        }
    }


}
