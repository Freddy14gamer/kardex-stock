package dev.freddy.kardex;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.web.server.ResponseStatusException;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties="spring.datasource.url=jdbc:h2:mem:inventory")
class InventoryTest {
    @Autowired Inventory stock;

    @Test void repeatedDeliveryDoesNotDoubleStock() {
        stock.create("A", "Arroz", 2);
        var first = stock.move("A", "IN", 10);
        stock.move("A", "OUT", -3);
        assertEquals(first, stock.move("A", "IN", 10));
        assertEquals(7, stock.history("A").getFirst().balance());
        assertThrows(ResponseStatusException.class, () -> stock.move("A", "IN", 9));
    }

    @Test void onlyOneBuyerGetsLastItem() throws Exception {
        stock.create("B", "Papel", 1);
        stock.move("B", "START", 1);
        var start = new CyclicBarrier(2);
        try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
            Callable<Integer> buy = () -> {
                start.await(5, TimeUnit.SECONDS);
                try {
                    stock.move("B", "order-" + Thread.currentThread().threadId(), -1);
                    return 1;
                } catch (ResponseStatusException e) {
                    assertEquals(409, e.getStatusCode().value());
                    return 0;
                }
            };
            var a = pool.submit(buy);
            var b = pool.submit(buy);
            assertEquals(1, a.get() + b.get());
        }
        assertEquals(0, stock.history("B").getFirst().balance());
        assertEquals(2, stock.history("B").size());
    }

    @Test void rejectsUnknownSku() {
        assertEquals(404, assertThrows(ResponseStatusException.class,
                () -> stock.move("Z", "X", 1)).getStatusCode().value());
    }
}
