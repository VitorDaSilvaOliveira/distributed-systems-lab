package dev.lab.orderapi;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/orders")
public class OrderController {

    public record CreateOrder(
            @NotBlank String customer, @Positive BigDecimal amount) {}

    public record Order(long id, String customer, BigDecimal amount, String status, Instant createdAt) {}

    private final OrderRepository orders;
    private final OrderCreatedPublisher events;

    OrderController(OrderRepository orders, OrderCreatedPublisher events) {
        this.orders = orders;
        this.events = events;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Order create(@Valid @RequestBody CreateOrder in) {
        var order = orders.save(new OrderEntity(in.customer(), in.amount(), "CREATED", Instant.now()))
                .toOrder();
        // Two separate writes (PostgreSQL, then RabbitMQ): if the broker is down, the order is stored but
        // the event is lost. That gap is the subject of step #4 (outbox pattern).
        events.publish(order);
        return order;
    }

    @GetMapping
    public List<Order> list() {
        return orders.findAll(Sort.by("id")).stream().map(OrderEntity::toOrder).toList();
    }

    @GetMapping("/{id}")
    public Order get(@PathVariable long id) {
        return orders.findById(id)
                .map(OrderEntity::toOrder)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "order " + id + " not found"));
    }
}
