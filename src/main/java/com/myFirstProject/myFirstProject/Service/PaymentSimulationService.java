package com.myFirstProject.myFirstProject.Service;

import com.myFirstProject.myFirstProject.DTO.SimulationOrderResponse;
import com.myFirstProject.myFirstProject.DTO.SimulationPaymentRequest;
import com.myFirstProject.myFirstProject.Repository.CartRepository;
import com.myFirstProject.myFirstProject.Repository.OrderRepository;
import com.myFirstProject.myFirstProject.Repository.UserRepository;
import com.myFirstProject.myFirstProject.entity.*;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class PaymentSimulationService {

    private final UserRepository userRepository;
    private final CartRepository cartRepository;
    private final OrderRepository orderRepository;

    @Value("${payment.simulation.enabled:false}")
    private boolean simulationEnabled;

    @Transactional
    public SimulationOrderResponse createOrder(Long userId, String address) {
        requireEnabled();
        Users user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));
        Cart cart = cartRepository.findByUser_Id(userId);
        if (cart == null || cart.getItems().isEmpty()) {
            throw new IllegalArgumentException("Cart is empty");
        }

        double total = cart.getItems().stream()
                .mapToDouble(item -> item.getProduct().getPrice() * item.getQuantity())
                .sum();
        if (!Double.isFinite(total) || total <= 0) {
            throw new IllegalArgumentException("Order amount must be positive");
        }

        Order order = new Order();
        order.setUser(user);
        order.setTotalPrice(total);
        order.setStatus("CREATED");
        order.setPaymentMethod("SIMULATED");
        order.setShippingAddress(address);
        order.setCreatedAt(LocalDateTime.now());

        List<OrderItem> orderItems = new ArrayList<>();
        for (CartItem cartItem : cart.getItems()) {
            OrderItem item = new OrderItem();
            item.setOrder(order);
            item.setProductId(cartItem.getProduct().getProductId());
            item.setProductName(cartItem.getProduct().getTitle());
            item.setProductImage(cartItem.getProduct().getThumbnailImage());
            item.setProductPrice(cartItem.getProduct().getPrice());
            item.setQuantity(cartItem.getQuantity());
            orderItems.add(item);
        }
        order.setItems(orderItems);
        orderRepository.save(order);
        return new SimulationOrderResponse(order.getId(), total, "INR", order.getStatus(),
                new String[]{"SUCCESS", "FAILURE"});
    }

    @Transactional
    public Order completePayment(Long userId, SimulationPaymentRequest request) {
        requireEnabled();
        if (request.getOrderId() == null || request.getOutcome() == null) {
            throw new IllegalArgumentException("Order ID and payment outcome are required");
        }
        String outcome = request.getOutcome().trim().toUpperCase();
        if (!outcome.equals("SUCCESS") && !outcome.equals("FAILURE")) {
            throw new IllegalArgumentException("Outcome must be SUCCESS or FAILURE");
        }

        Order order = orderRepository.findById(request.getOrderId())
                .orElseThrow(() -> new IllegalArgumentException("Order not found"));
        if (order.getUser() == null || !order.getUser().getId().equals(userId)) {
            throw new IllegalArgumentException("Order does not belong to this user");
        }
        if (!"SIMULATED".equals(order.getPaymentMethod()) || !"CREATED".equals(order.getStatus())) {
            throw new IllegalArgumentException("Order is not awaiting a simulated payment");
        }

        if (outcome.equals("SUCCESS")) {
            order.setStatus("PAID");
            order.setSimulatedPaymentId("SIM-" + UUID.randomUUID());
            clearCartIfUnchanged(userId, order);
        } else {
            order.setStatus("PAYMENT_FAILED");
        }
        return orderRepository.save(order);
    }

    private void clearCartIfUnchanged(Long userId, Order paidOrder) {
        Cart cart = cartRepository.findByUser_Id(userId);
        if (cart == null || cart.getItems().size() != paidOrder.getItems().size()) return;
        boolean matches = paidOrder.getItems().stream().allMatch(orderedItem -> cart.getItems().stream()
                .anyMatch(cartItem -> cartItem.getProduct().getProductId().equals(orderedItem.getProductId())
                        && cartItem.getQuantity() == orderedItem.getQuantity()));
        if (matches) {
            cart.getItems().clear();
            cart.setTotalPrice(0);
            cartRepository.save(cart);
        }
    }

    private void requireEnabled() {
        if (!simulationEnabled) {
            throw new IllegalStateException("Payment simulation is disabled");
        }
    }
}
