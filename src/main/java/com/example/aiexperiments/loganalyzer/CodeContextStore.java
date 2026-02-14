package com.example.aiexperiments.loganalyzer;

import com.example.aiexperiments.loganalyzer.LogAnalyzerModels.*;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.stream.Collectors;

@Component
public class CodeContextStore {

    // Simulated codebase (in production, index actual files)
    private final Map<String, CodeFile> codebase = new HashMap<>();

    public CodeContextStore() {
        loadSampleCodebase();
    }

    private void loadSampleCodebase() {

        // UserService.java
        codebase.put("UserService.java", new CodeFile(
                "UserService.java",
                "com/example/service/UserService.java",
                """
                package com.example.service;
                
                import com.example.repository.UserRepository;
                import com.example.model.User;
                import org.springframework.stereotype.Service;
                
                @Service
                public class UserService {
                    
                    private final UserRepository userRepository;
                    
                    public UserService(UserRepository userRepository) {
                        this.userRepository = userRepository;
                    }
                    
                    public User getUser(Long id) {
                        // BUG: Can return null, not handled by callers
                        return userRepository.findById(id).orElse(null);
                    }
                    
                    public User getUserByEmail(String email) {
                        return userRepository.findByEmail(email);
                    }
                    
                    public void updateUser(User user) {
                        // BUG: No validation before save
                        userRepository.save(user);
                    }
                    
                    public void deleteUser(Long id) {
                        userRepository.deleteById(id);
                    }
                }
                """,
                "java"
        ));

        // UserController.java
        codebase.put("UserController.java", new CodeFile(
                "UserController.java",
                "com/example/controller/UserController.java",
                """
                package com.example.controller;
                
                import com.example.service.UserService;
                import com.example.model.User;
                import org.springframework.web.bind.annotation.*;
                
                @RestController
                @RequestMapping("/api/users")
                public class UserController {
                    
                    private final UserService userService;
                    
                    public UserController(UserService userService) {
                        this.userService = userService;
                    }
                    
                    @GetMapping("/{id}")
                    public User findUser(@PathVariable Long id) {
                        // BUG: Doesn't handle null from service
                        User user = userService.getUser(id);
                        return user;  // Can throw NPE when accessing user properties
                    }
                    
                    @PostMapping
                    public User createUser(@RequestBody User user) {
                        // BUG: No input validation
                        return userService.createUser(user);
                    }
                    
                    @PutMapping("/{id}")
                    public User updateUser(@PathVariable Long id, @RequestBody User user) {
                        user.setId(id);
                        userService.updateUser(user);
                        return user;
                    }
                }
                """,
                "java"
        ));

        // OrderService.java
        codebase.put("OrderService.java", new CodeFile(
                "OrderService.java",
                "com/example/service/OrderService.java",
                """
                package com.example.service;
                
                import com.example.model.Order;
                import com.example.repository.OrderRepository;
                import org.springframework.stereotype.Service;
                import org.springframework.transaction.annotation.Transactional;
                
                @Service
                public class OrderService {
                    
                    private final OrderRepository orderRepository;
                    private final UserService userService;
                    private final PaymentService paymentService;
                    
                    public OrderService(OrderRepository orderRepository, 
                                       UserService userService,
                                       PaymentService paymentService) {
                        this.orderRepository = orderRepository;
                        this.userService = userService;
                        this.paymentService = paymentService;
                    }
                    
                    @Transactional
                    public Order createOrder(Long userId, Order order) {
                        // BUG: User might not exist
                        User user = userService.getUser(userId);
                        order.setUser(user);  // NPE if user is null
                        
                        // BUG: Payment might fail, but order is saved anyway
                        orderRepository.save(order);
                        paymentService.processPayment(order);
                        
                        return order;
                    }
                    
                    public List<Order> getUserOrders(Long userId) {
                        return orderRepository.findByUserId(userId);
                    }
                }
                """,
                "java"
        ));

        // KafkaConsumer.java
        codebase.put("KafkaEventConsumer.java", new CodeFile(
                "KafkaEventConsumer.java",
                "com/example/kafka/KafkaEventConsumer.java",
                """
                package com.example.kafka;
                
                import com.example.service.OrderService;
                import org.springframework.kafka.annotation.KafkaListener;
                import org.springframework.stereotype.Service;
                import com.fasterxml.jackson.databind.ObjectMapper;
                
                @Service
                public class KafkaEventConsumer {
                    
                    private final OrderService orderService;
                    private final ObjectMapper objectMapper;
                    
                    public KafkaEventConsumer(OrderService orderService) {
                        this.orderService = orderService;
                        this.objectMapper = new ObjectMapper();
                    }
                    
                    @KafkaListener(topics = "order-events", groupId = "order-group")
                    public void handleOrderEvent(String message) {
                        // BUG: No error handling for JSON parsing
                        OrderEvent event = objectMapper.readValue(message, OrderEvent.class);
                        
                        // BUG: No error handling for processing
                        orderService.processEvent(event);
                    }
                    
                    @KafkaListener(topics = "user-events", groupId = "user-group")
                    public void handleUserEvent(String message) {
                        // BUG: No dead letter queue for failed messages
                        UserEvent event = objectMapper.readValue(message, UserEvent.class);
                        userService.processEvent(event);
                    }
                }
                """,
                "java"
        ));

        // DatabaseConfig.java
        codebase.put("DatabaseConfig.java", new CodeFile(
                "DatabaseConfig.java",
                "com/example/config/DatabaseConfig.java",
                """
                package com.example.config;
                
                import org.springframework.context.annotation.Configuration;
                import org.springframework.context.annotation.Bean;
                import javax.sql.DataSource;
                import com.zaxxer.hikari.HikariConfig;
                import com.zaxxer.hikari.HikariDataSource;
                
                @Configuration
                public class DatabaseConfig {
                    
                    @Bean
                    public DataSource dataSource() {
                        HikariConfig config = new HikariConfig();
                        config.setJdbcUrl("jdbc:mysql://localhost:3306/mydb");
                        config.setUsername("root");
                        config.setPassword("password");
                        
                        // BUG: Connection pool too small for production
                        config.setMaximumPoolSize(5);
                        
                        // BUG: No connection timeout configured
                        // config.setConnectionTimeout(30000);
                        
                        return new HikariDataSource(config);
                    }
                }
                """,
                "java"
        ));

        System.out.println("📁 Loaded " + codebase.size() + " code files into context store");
    }

    // Search for relevant code files
    public CodeSearchResult searchCode(String query) {
        String queryLower = query.toLowerCase();

        List<CodeFile> relevant = codebase.values().stream()
                .filter(file -> {
                    String content = file.content().toLowerCase();
                    String name = file.fileName().toLowerCase();

                    // Check if query terms appear in file
                    return queryLower.contains(name.replace(".java", "")) ||
                            containsKeywords(content, queryLower);
                })
                .collect(Collectors.toList());

        return new CodeSearchResult(relevant, relevant.size());
    }

    // Search by class name
    public Optional<CodeFile> findByClassName(String className) {
        String fileName = className + ".java";
        return Optional.ofNullable(codebase.get(fileName));
    }

    // Search by file path in stack trace
    public List<CodeFile> findByStackTrace(String stackTrace) {
        List<CodeFile> found = new ArrayList<>();

        for (CodeFile file : codebase.values()) {
            if (stackTrace.contains(file.fileName().replace(".java", ""))) {
                found.add(file);
            }
        }

        return found;
    }

    private boolean containsKeywords(String content, String query) {
        String[] keywords = query.split("[\\s,.:()]+");
        int matches = 0;

        for (String keyword : keywords) {
            if (keyword.length() > 3 && content.contains(keyword)) {
                matches++;
            }
        }

        return matches >= 2;
    }

    // Add new code file
    public void addCodeFile(CodeFile file) {
        codebase.put(file.fileName(), file);
    }

    // Get all files
    public List<CodeFile> getAllFiles() {
        return new ArrayList<>(codebase.values());
    }
}