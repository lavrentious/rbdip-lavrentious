package com.rbdip.bookstore.order;

import com.rbdip.bookstore.product.Product;
import com.rbdip.bookstore.product.ProductRepository;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderService {

    private static final String DEFAULT_CUSTOMER_TYPE = "regular";

    private final OrderValidator orderValidator;
    private final ProductRepository productRepository;
    private final CustomerRepository customerRepository;
    private final OrderRepository orderRepository;
    private final OrderNotificationService notificationService;
    private final PricingCalculator pricingCalculator;

    public OrderService(
            OrderValidator orderValidator,
            ProductRepository productRepository,
            CustomerRepository customerRepository,
            OrderRepository orderRepository,
            OrderNotificationService notificationService,
            PricingCalculator pricingCalculator) {
        this.orderValidator = orderValidator;
        this.productRepository = productRepository;
        this.customerRepository = customerRepository;
        this.orderRepository = orderRepository;
        this.notificationService = notificationService;
        this.pricingCalculator = pricingCalculator;
    }

    @Transactional
    public Order createOrder(CreateOrderRequest request) {
        orderValidator.validate(request);

        List<OrderLine> lines = resolveLines(request.items());
        BigDecimal total = pricingCalculator.calculateOrderTotal(
                pricingLines(lines),
                request.customerType() == null ? DEFAULT_CUSTOMER_TYPE : request.customerType(),
                request.couponCode());

        Order order = new Order(resolveCustomer(request), Order.STATUS_NEW);
        for (OrderLine line : lines) {
            order.addItem(line.product(), line.quantity());
        }
        Order savedOrder = orderRepository.save(order);

        notificationService.sendConfirmationEmail(request.customerFullName(), savedOrder.getId(), total);

        return savedOrder;
    }

    private Customer resolveCustomer(CreateOrderRequest request) {
        Customer candidate = new Customer(
                request.customerFullName(), request.customerAddress(), request.customerPhone());
        customerRepository.insertIfAbsent(
                candidate.getFirstName(), candidate.getLastName(), candidate.getAddress(), candidate.getPhone());
        return customerRepository.findByFirstNameAndLastName(candidate.getFirstName(), candidate.getLastName())
                .orElseThrow();
    }

    private List<OrderLine> resolveLines(List<CreateOrderRequest.Item> items) {
        List<OrderLine> lines = new ArrayList<>();
        for (CreateOrderRequest.Item item : items) {
            Product product = productRepository.findById(item.productId())
                    .orElseThrow(() -> new IllegalArgumentException("product " + item.productId() + " not found"));
            int quantity = item.quantity() == null ? 1 : item.quantity();
            lines.add(new OrderLine(product, quantity));
        }
        return lines;
    }

    private static List<PricingCalculator.LineItem> pricingLines(List<OrderLine> lines) {
        return lines.stream()
                .map(line -> new PricingCalculator.LineItem(line.product().getPrice(), line.quantity()))
                .toList();
    }
}
