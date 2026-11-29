import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.strathclyde.client.Client;
import org.strathclyde.common.Role;
import org.strathclyde.server.ClientRegistry;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

public class ClientRegistryTest {
    private ClientRegistry registry;

    @BeforeEach
    void setUp(){
        registry = new ClientRegistry();
    }
    @Test
    void addClientAssignsDifferentIds(){
        Client a = registry.addClient(Role.CLIENT, null);
        Client b = registry.addClient(Role.ADMIN, null);

        assertNotEquals(a.getId(), b.getId());
        assertEquals(2, registry.listClients().size());
    }

    @Test
    void removeClientOnlyRemovesThatClient(){
        Client a = registry.addClient(Role.CLIENT, null);
        Client b = registry.addClient(Role.CLIENT, null);

        registry.removeClient(a.getId());

        List<Client> remaining = registry.listClients();
        assertEquals(1, remaining.size());
        assertEquals(b.getId(), remaining.get(0).getId());
    }

    @Test
    void listClientsReturnsACopy(){
        registry.addClient(Role.CLIENT, null);

        List<Client> copy = registry.listClients();
        copy.clear();

        assertEquals(1, registry.listClients().size());
    }

    @Test
    //Test ID: 15
    void concurrentAddsGiveUniqueIds() throws Exception{
        final int threads = 20;
        final int perThread = 5;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        final CountDownLatch start = new CountDownLatch(1);
        List<Future<List<Integer>>> futures = new ArrayList<>();

        for(int t = 0; t< threads; t++){
            futures.add(pool.submit(new Callable<List<Integer>>() {
                @Override
                public List<Integer> call() throws Exception {
                    start.await(); //all threads start together
                    List<Integer> ids = new ArrayList<>();
                    for (int i = 0; i<perThread; i++){
                        ids.add(registry.addClient(Role.CLIENT, null).getId());
                    }
                    return ids;
                }
            }));
        }
        start.countDown();

        Set<Integer> allIds = new HashSet<>();
        for (Future<List<Integer>> f:futures){
            allIds.addAll(f.get(5, TimeUnit.SECONDS));
        }
        pool.shutdownNow();

        assertEquals(threads * perThread, allIds.size()); //no duplicate ids
        assertEquals(threads * perThread, registry.listClients().size()); //nothing lost
    }

    @Test
    void concurrentAddRemoveAndListDoNotFail() throws Exception{
        ExecutorService pool = Executors.newFixedThreadPool(8);
        List<Future<?>> futures = new ArrayList<>();

        for(int w = 0; w < 4; w++){
            futures.add(pool.submit(new Runnable() {
                @Override
                public void run() {
                    for (int i = 0; i < 500; i++){
                        Client client = registry.addClient(Role.CLIENT, null);
                        registry.removeClient(client.getId());
                    }
                }
            }));
        }
        for (int r = 0; r < 4; r++){
            futures.add(pool.submit(new Runnable(){
                @Override
                public void run(){
                    for (int i = 0; i < 500; i++){
                        for (Client c : registry.listClients()){
                            c.getId();
                        }
                    }
                 }
            }));
        }

        for(Future<?> f:futures){
            f.get(10, TimeUnit.SECONDS); //rethrows if any task threw
        }
        pool.shutdownNow();
        assertEquals(0, registry.listClients().size());
    }


}
