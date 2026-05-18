package dev.elder.order_ms.service;

import dev.elder.order_ms.dto.OrderResponse;
import dev.elder.order_ms.entity.OrderEntity;
import dev.elder.order_ms.entity.OrderItem;
import dev.elder.order_ms.listener.dto.OrderCreatedEvent;

import dev.elder.order_ms.repository.OrderRepository;

import org.bson.Document;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static org.springframework.data.mongodb.core.aggregation.Aggregation.*;

@Service
public class OrderService {

    private final OrderRepository orderRepository;
    private final MongoTemplate mongoTemplate;

    public OrderService(OrderRepository orderRepository, MongoTemplate mongoTemplate) {
        this.orderRepository = orderRepository;
        this.mongoTemplate = mongoTemplate;
    }

    @Transactional
    public void save(OrderCreatedEvent event) {
        OrderEntity order = new OrderEntity();
        order.setOrderId(event.codigoPedido());
        order.setCustomerId(event.codigoCliente());
        order.setTotal(event.itens().stream().map(pedido -> pedido.preco().multiply(BigDecimal.valueOf(pedido.quantidade()))).reduce(BigDecimal.ZERO, (total, precoItem) -> total.add(precoItem)));
        order.addItens(event.itens().stream().map(item -> new OrderItem(item.produto(), item.quantidade(), item.preco())).toList());
        orderRepository.save(order);
    }

    public Page<OrderResponse> findAllByCustomerId(Long customerId, PageRequest pageRequest) {
        var orders = orderRepository.findAllByCustomerId(customerId, pageRequest);
        return orders.map(order -> OrderResponse.fromEntity(order));
    }

    public BigDecimal findTotalOnOrdersByCustomerId(Long customerId) {
        var aggregations = newAggregation(
                match(Criteria.where("customerId").is(customerId)),
                group().sum("total").as("total")
        );

        var response = mongoTemplate.aggregate(aggregations, "tb_orders", Document.class);
        return new BigDecimal(response.getUniqueMappedResult().get("total").toString());
    }

}
