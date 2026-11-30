import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.strathclyde.model.MaintenanceTeam;
import org.strathclyde.model.TeamState;
import org.strathclyde.model.Transport;
import org.strathclyde.model.TransportState;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

class MaintenanceTeamTest {

    private final LocalDateTime departure =
            LocalDateTime.parse("2026-11-27T10:00");

    //Helper method to create transport in DOCKED state
    private Transport createDockedTransport(String id) {
        Transport transport = new Transport(id, 100, 0, departure);
        transport.setState(TransportState.DOCKED);
        return transport;
    }

    //Constructor Tests
    @Test
    void createMaintenanceTeamSuccessfully() {
        MaintenanceTeam team = new MaintenanceTeam("MT001");

        assertEquals("MT001", team.getId());
        Assertions.assertEquals(TeamState.AVAILABLE, team.getTeamState());
        assertNull(team.getTransport());
    }


    @Test
    void createMaintenanceTeamWithNullId() {
        try {
            new MaintenanceTeam(null);
            fail("Expected IllegalArgumentException");
        } catch (IllegalArgumentException e) {
            assertEquals("Maintenance team id is required", e.getMessage());
        }
    }

    @Test
    void createMaintenanceTeamWithEmptyId() {
        try {
            new MaintenanceTeam("");
            fail("Expected IllegalArgumentException");
        } catch (IllegalArgumentException e) {
            assertEquals("Maintenance team id is required", e.getMessage());
        }
    }

    @Test
    void createMaintenanceTeamWithBlankId() {
        try {
            new MaintenanceTeam("   ");
            fail("Expected IllegalArgumentException");
        } catch (IllegalArgumentException e) {
            assertEquals("Maintenance team id is required", e.getMessage());
        }
    }

    //Assign team tests
    @Test
    void assignTeamSuccessfully() {
        MaintenanceTeam team = new MaintenanceTeam("MT001");
        Transport transport = createDockedTransport("T001");

        team.assignTeam(transport);

        assertEquals(TeamState.BUSY, team.getTeamState());
        assertEquals(transport, team.getTransport());
        assertEquals(team, transport.getMaintenanceTeam());
        assertEquals(TransportState.SERVICING, transport.getState());
    }

    @Test
    void assignTeamWithNullTransport() {
        MaintenanceTeam team = new MaintenanceTeam("MT001");

        try {
            team.assignTeam(null);
            fail("Expected IllegalArgumentException");
        } catch (IllegalArgumentException e) {
            assertEquals("Transport is required", e.getMessage());
        }

        assertEquals(TeamState.AVAILABLE, team.getTeamState());
    }

    @Test
    void assignTeamWhenTeamIsAlreadyBusy() {
        MaintenanceTeam team = new MaintenanceTeam("MT001");

        Transport firstTransport = createDockedTransport("T001");
        Transport secondTransport = createDockedTransport("T002");

        team.assignTeam(firstTransport);

        try {
            team.assignTeam(secondTransport);
            fail("Expected IllegalArgumentException");
        } catch (IllegalArgumentException e) {
            assertEquals("Team MT001 is not available", e.getMessage());
        }

        assertEquals(firstTransport, team.getTransport());
    }

    @Test
    void assignTeamWhenTransportIsNotDocked() {
        MaintenanceTeam team = new MaintenanceTeam("MT001");

        Transport transport = new Transport(
                "T001", 100, 0, departure
        );

        try {
            team.assignTeam(transport);
            fail("Expected IllegalArgumentException");
        } catch (IllegalArgumentException e) {
            assertEquals("Transport T001 is not docked", e.getMessage());
        }

        assertEquals(TeamState.AVAILABLE, team.getTeamState());
    }

    @Test
    void assignTeamWhenTransportAlreadyHasTeam() {
        MaintenanceTeam team = new MaintenanceTeam("MT001");
        Transport transport = createDockedTransport("T001");

        MaintenanceTeam existingTeam = new MaintenanceTeam("MT002");
        transport.setMaintenanceTeam(existingTeam);

        try {
            team.assignTeam(transport);
            fail("Expected IllegalArgumentException");
        } catch (IllegalArgumentException e) {
            assertEquals(
                    "Transport T001 already has a maintenance team",
                    e.getMessage()
            );
        }

        assertEquals(TeamState.AVAILABLE, team.getTeamState());
    }

    //Complete maintenance tests

    @Test
    void completeMaintenanceSuccessfully() {
        MaintenanceTeam team = new MaintenanceTeam("MT001");
        Transport transport = createDockedTransport("T001");

        team.assignTeam(transport);
        team.completeMaintenance();

        assertEquals(TeamState.AVAILABLE, team.getTeamState());
        assertNull(team.getTransport());
        assertNull(transport.getMaintenanceTeam());
        assertEquals(TransportState.READY, transport.getState());
    }

    @Test
    void completeMaintenanceWhenTeamIsNotAssigned() {
        MaintenanceTeam team = new MaintenanceTeam("MT001");

        try {
            team.completeMaintenance();
            fail("Expected IllegalArgumentException");
        } catch (IllegalArgumentException e) {
            assertEquals(
                    "Team MT001 is not assigned to a transport",
                    e.getMessage()
            );
        }
    }

    @Test
    void completeMaintenanceWhenTransportIsNotBeingServiced() {
        MaintenanceTeam team = new MaintenanceTeam("MT001");
        Transport transport = createDockedTransport("T001");

        team.assignTeam(transport);


        transport.setState(TransportState.READY);

        try {
            team.completeMaintenance();
            fail("Expected IllegalArgumentException");
        } catch (IllegalArgumentException e) {
            assertEquals(
                    "Transport T001 is not being serviced",
                    e.getMessage()
            );
        }
    }

    @Test
    void completeMaintenanceWhenTeamAssignmentIsInconsistent() {
        MaintenanceTeam team = new MaintenanceTeam("MT001");
        Transport transport = createDockedTransport("T001");

        team.assignTeam(transport);


        transport.setMaintenanceTeam(null);

        try {
            team.completeMaintenance();
            fail("Expected IllegalArgumentException");
        } catch (IllegalArgumentException e) {
            assertEquals(
                    "Transport maintenance team assignment is inconsistent",
                    e.getMessage()
            );
        }
    }


    //Test ID 19
    @RepeatedTest(20)
    void whenMaintenanceTeamIsAssigned_thenTransportStateIsUpdatedToREADYAfterTeanAssigment() throws ExecutionException, InterruptedException, TimeoutException {

        MaintenanceTeam maintenanceTeam = new MaintenanceTeam("MT1");
        Transport transport = new Transport("T1", 300, 100, LocalDateTime.now());
        int numberOfThreads = 2;
        ExecutorService executor = Executors.newFixedThreadPool(numberOfThreads);
        CountDownLatch countDownLatch = new CountDownLatch(1);
        CountDownLatch countDownLatch2 = new CountDownLatch(1);
        List<Future<Transport>> futures = new ArrayList<>();

        futures.add(executor.submit(() -> {
            countDownLatch.await();
            transport.setState(TransportState.DOCKED);
            countDownLatch2.countDown();
            maintenanceTeam.assignTeam(transport);
            return null;
        }));

        futures.add(executor.submit(() -> {
            countDownLatch2.await();
            Thread.sleep(50);
            try {
                transport.setState(TransportState.SERVICING);
                transport.setState(TransportState.READY);
            } catch (IllegalArgumentException e) {
                // do nothing
            }
            return null;
        }));
        countDownLatch.countDown();


        for (Future<Transport> future : futures) {
            future.get(3, TimeUnit.SECONDS);
        }


        assertEquals(transport, maintenanceTeam.getTransport());
        assertEquals(maintenanceTeam, transport.getMaintenanceTeam());
        assertSame(TransportState.READY, transport.getState());
        assertSame(TeamState.BUSY, maintenanceTeam.getTeamState());

        executor.shutdown();
    }


    //Test ID 20
    @RepeatedTest(20)
    void whenMaintenanceIsCompleted_thenTransportStateIsUpdatedToDEPARTEDAfterTeanAssigment() throws ExecutionException, InterruptedException, TimeoutException {

        MaintenanceTeam maintenanceTeam = new MaintenanceTeam("MT1");
        Transport transport = new Transport("T1", 300, 100, LocalDateTime.now());
        transport.setState(TransportState.DOCKED);
        maintenanceTeam.assignTeam(transport);
        int numberOfThreads = 2;
        ExecutorService executor = Executors.newFixedThreadPool(numberOfThreads);
        CountDownLatch countDownLatch = new CountDownLatch(1);
        CountDownLatch countDownLatch2 = new CountDownLatch(1);
        List<Future<Transport>> futures = new ArrayList<>();

        futures.add(executor.submit(() -> {
            countDownLatch.await();
            countDownLatch2.countDown();
            maintenanceTeam.completeMaintenance();

            return null;
        }));

        futures.add(executor.submit(() -> {
            countDownLatch2.await();
            Thread.sleep(50);
            try {
                transport.setState(TransportState.DEPARTED);
            } catch (IllegalArgumentException e) {
                // do nothing
            }
            return null;
        }));
        countDownLatch.countDown();


        for (Future<Transport> future : futures) {
            future.get(3, TimeUnit.SECONDS);
        }


        assertNull(maintenanceTeam.getTransport());
        assertNull(transport.getMaintenanceTeam());
        assertSame(TransportState.DEPARTED, transport.getState());
        assertSame(TeamState.AVAILABLE, maintenanceTeam.getTeamState());

        executor.shutdown();
    }


    //Test ID 21
    @RepeatedTest(50)
    void whenMaintenanceIsCompletedBeforeRestoreTransport_thenMaintenanceCompletionShouldFinishBeforeRestoringTransport() {
        int numberOfThreads = 2;
        MaintenanceTeam maintenanceTeam = new MaintenanceTeam("MT1");
        Transport transport = new Transport("T1", 300, 100, LocalDateTime.now());
        transport.setState(TransportState.DOCKED);
        maintenanceTeam.assignTeam(transport);

        ExecutorService executor = Executors.newFixedThreadPool(numberOfThreads);
        CountDownLatch countDownLatch = new CountDownLatch(1);
        CountDownLatch countDownLatch2 = new CountDownLatch(1);
        List<Future<Object>> futures = new ArrayList<>();

        futures.add(executor.submit(() ->
                {
                    countDownLatch.await();
                    countDownLatch2.countDown();
                    maintenanceTeam.completeMaintenance();
                    return null;

                }
        ));

        futures.add(executor.submit(() ->
                {
                    countDownLatch2.await();
                    Thread.sleep(50);
                    maintenanceTeam.restoreTransport(transport);
                    return null;
                }
        ));

        countDownLatch.countDown();

        for (Future<Object> future : futures) {
            try {
                future.get(3, TimeUnit.SECONDS);
            } catch (Exception e) {
                System.out.println("Exception: " + e);
            }
        }

        executor.shutdown();

        assertSame(transport, maintenanceTeam.getTransport());
        assertSame(TeamState.BUSY, maintenanceTeam.getTeamState());
        assertSame(maintenanceTeam, transport.getMaintenanceTeam());
        assertSame(TransportState.READY, transport.getState());
    }

}
