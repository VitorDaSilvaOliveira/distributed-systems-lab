package dev.lab.orderapi;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(OrderController.class)
class OrderControllerTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private OrderRepository orders;

    @MockitoBean
    private OrderCreatedPublisher events;

    private static OrderEntity stored(long id, String customer) {
        var entity = new OrderEntity(customer, new BigDecimal("99.9"), "CREATED", Instant.now());
        ReflectionTestUtils.setField(entity, "id", id); // the database assigns it
        return entity;
    }

    @Test
    void createsOrder() throws Exception {
        when(orders.save(any())).thenAnswer(call -> {
            OrderEntity entity = call.getArgument(0);
            ReflectionTestUtils.setField(entity, "id", 7L);
            return entity;
        });

        mvc.perform(post("/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"customer\":\"ana\",\"amount\":99.9}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(7))
                .andExpect(jsonPath("$.status").value("CREATED"));

        verify(events)
                .publish(argThat(order -> order.id() == 7 && order.customer().equals("ana")));
    }

    @Test
    void rejectsInvalidOrder() throws Exception {
        mvc.perform(post("/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"customer\":\"\",\"amount\":-1}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(orders, events);
    }

    @Test
    void listsOrders() throws Exception {
        mvc.perform(get("/orders")).andExpect(status().isOk());
    }

    @Test
    void getsOneOrder() throws Exception {
        when(orders.findById(3L)).thenReturn(Optional.of(stored(3, "bia")));

        mvc.perform(get("/orders/3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.customer").value("bia"));
    }

    @Test
    void unknownOrderIsNotFound() throws Exception {
        when(orders.findById(404L)).thenReturn(Optional.empty());

        mvc.perform(get("/orders/404")).andExpect(status().isNotFound());
    }
}
