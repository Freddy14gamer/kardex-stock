package dev.freddy.kardex;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;

@RestController
@RequestMapping("/api/products")
class StockApi {
    record NewProduct(@NotNull @Pattern(regexp="[A-Z0-9-]{1,32}") String sku,
                      @NotBlank @Size(max=100) String name, @NotNull @Min(0) Integer minimum) {}
    record Change(@NotBlank @Size(max=64) String reference, @NotNull Integer delta) {}

    private final Inventory inventory;

    StockApi(Inventory inventory) {
        this.inventory = inventory;
    }

    @GetMapping
    List<Inventory.Product> products() {
        return inventory.products();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    void create(@Valid @RequestBody NewProduct product) {
        inventory.create(product.sku(), product.name(), product.minimum());
    }

    @PostMapping("/{sku}/movements")
    Inventory.Movement move(@PathVariable String sku, @Valid @RequestBody Change change) {
        if (change.delta() == 0) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cantidad cero");
        return inventory.move(sku, change.reference().strip(), change.delta());
    }

    @GetMapping("/{sku}/movements")
    List<Inventory.Movement> history(@PathVariable String sku) {
        return inventory.history(sku);
    }

    @ExceptionHandler(DuplicateKeyException.class)
    ProblemDetail duplicate() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "Código o referencia duplicados");
    }
}
