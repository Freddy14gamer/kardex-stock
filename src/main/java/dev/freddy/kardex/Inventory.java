package dev.freddy.kardex;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;

import java.time.OffsetDateTime;
import java.util.List;

@Service
public class Inventory {
    public record Product(String sku, String name, int minimum, long stock) {}
    public record Movement(String reference, String sku, int delta, long balance, OffsetDateTime createdAt) {}

    private final JdbcClient db;

    public Inventory(JdbcClient db) {
        this.db = db;
    }

    public void create(String sku, String name, int minimum) {
        db.sql("INSERT INTO product(sku, name, minimum) VALUES (?, ?, ?)")
                .params(sku, name.strip(), minimum).update();
    }

    public List<Product> products() {
        return db.sql("SELECT * FROM product ORDER BY name, sku").query(Product.class).list();
    }

    public List<Movement> history(String sku) {
        return db.sql("SELECT * FROM movement WHERE sku = ? ORDER BY id DESC LIMIT 50")
                .param(sku).query(Movement.class).list();
    }

    @Transactional
    public Movement move(String sku, String reference, int delta) {
        // Serializar por producto permite que otro SKU se siga vendiendo.
        long current = db.sql("SELECT stock FROM product WHERE sku = ? FOR UPDATE")
                .param(sku).query(Long.class).optional()
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Producto inexistente"));
        var previous = db.sql("SELECT * FROM movement WHERE reference = ?")
                .param(reference).query(Movement.class).optional();
        if (previous.isPresent()) {
            var saved = previous.get();
            if (saved.sku().equals(sku) && saved.delta() == delta) return saved;
            throw new ResponseStatusException(CONFLICT, "Referencia ya usada");
        }
        long next = Math.addExact(current, delta);
        if (next < 0) throw new ResponseStatusException(CONFLICT, "Stock insuficiente");
        db.sql("UPDATE product SET stock = ? WHERE sku = ?").params(next, sku).update();
        db.sql("INSERT INTO movement(reference, sku, delta, balance) VALUES (?, ?, ?, ?)")
                .params(reference, sku, delta, next).update();
        return db.sql("SELECT * FROM movement WHERE reference = ?")
                .param(reference).query(Movement.class).single();
    }
}
