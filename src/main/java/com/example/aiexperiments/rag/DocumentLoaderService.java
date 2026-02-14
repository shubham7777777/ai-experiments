package com.example.aiexperiments.rag;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class DocumentLoaderService {

    private final SimpleVectorStore vectorStore;

    public DocumentLoaderService(SimpleVectorStore vectorStore) {
        this.vectorStore = vectorStore;
    }

    // Load sample technical documentation
    public void loadSampleDocs() {
        System.out.println("\n📚 Loading sample documentation...\n");

        // Document 1: Spring Boot Exception Handling
        addDocument("spring-exceptions", """
            # Spring Boot Exception Handling Guide
            
            ## Global Exception Handler
            Use @ControllerAdvice to handle exceptions globally across all controllers.
            
            ```java
            @ControllerAdvice
            public class GlobalExceptionHandler {
                
                @ExceptionHandler(ResourceNotFoundException.class)
                public ResponseEntity<ErrorResponse> handleNotFound(ResourceNotFoundException ex) {
                    ErrorResponse error = new ErrorResponse("NOT_FOUND", ex.getMessage());
                    return ResponseEntity.status(HttpStatus.NOT_FOUND).body(error);
                }
                
                @ExceptionHandler(Exception.class)
                public ResponseEntity<ErrorResponse> handleGeneral(Exception ex) {
                    ErrorResponse error = new ErrorResponse("INTERNAL_ERROR", "Something went wrong");
                    return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(error);
                }
            }
            ```
            
            ## Custom Exception
            Create custom exceptions for specific error cases:
            
            ```java
            public class ResourceNotFoundException extends RuntimeException {
                public ResourceNotFoundException(String message) {
                    super(message);
                }
            }
            ```
            
            ## Best Practices
            - Always return consistent error response format
            - Log exceptions with proper context
            - Don't expose internal details to clients
            - Use appropriate HTTP status codes
            """);

        // Document 2: Kafka Integration
        addDocument("kafka-guide", """
            # Kafka Integration with Spring Boot
            
            ## Dependencies
            Add spring-kafka dependency to your pom.xml:
            ```xml
            <dependency>
                <groupId>org.springframework.kafka</groupId>
                <artifactId>spring-kafka</artifactId>
            </dependency>
            ```
            
            ## Configuration
            ```yaml
            spring:
              kafka:
                bootstrap-servers: localhost:9092
                consumer:
                  group-id: my-group
                  auto-offset-reset: earliest
                producer:
                  key-serializer: org.apache.kafka.common.serialization.StringSerializer
                  value-serializer: org.springframework.kafka.support.serializer.JsonSerializer
            ```
            
            ## Producer Example
            ```java
            @Service
            public class KafkaProducerService {
                
                @Autowired
                private KafkaTemplate<String, Object> kafkaTemplate;
                
                public void sendMessage(String topic, Object message) {
                    kafkaTemplate.send(topic, message);
                }
            }
            ```
            
            ## Consumer Example
            ```java
            @Service
            public class KafkaConsumerService {
                
                @KafkaListener(topics = "my-topic", groupId = "my-group")
                public void listen(String message) {
                    System.out.println("Received: " + message);
                }
            }
            ```
            
            ## Error Handling
            Use ErrorHandler for consumer errors:
            ```java
            @Bean
            public DefaultErrorHandler errorHandler() {
                return new DefaultErrorHandler(new FixedBackOff(1000L, 3));
            }
            ```
            """);

        // Document 3: Database Connection
        addDocument("database-config", """
            # Database Configuration Guide
            
            ## MySQL Configuration
            ```yaml
            spring:
              datasource:
                url: jdbc:mysql://localhost:3306/mydb
                username: root
                password: secret
                driver-class-name: com.mysql.cj.jdbc.Driver
              jpa:
                hibernate:
                  ddl-auto: update
                show-sql: true
            ```
            
            ## Connection Pooling with HikariCP
            ```yaml
            spring:
              datasource:
                hikari:
                  maximum-pool-size: 10
                  minimum-idle: 5
                  idle-timeout: 300000
                  connection-timeout: 20000
            ```
            
            ## MongoDB Configuration
            ```yaml
            spring:
              data:
                mongodb:
                  uri: mongodb://localhost:27017/mydb
            ```
            
            ## Redis Configuration
            ```yaml
            spring:
              redis:
                host: localhost
                port: 6379
                password: 
            ```
            
            ## Best Practices
            - Use environment variables for credentials
            - Enable connection pooling
            - Set appropriate timeouts
            - Use read replicas for scaling
            """);

        // Document 4: Authentication & Security
        addDocument("security-guide", """
            # Spring Security Authentication Guide
            
            ## JWT Authentication Setup
            
            ### Dependencies
            ```xml
            <dependency>
                <groupId>org.springframework.boot</groupId>
                <artifactId>spring-boot-starter-security</artifactId>
            </dependency>
            <dependency>
                <groupId>io.jsonwebtoken</groupId>
                <artifactId>jjwt</artifactId>
                <version>0.9.1</version>
            </dependency>
            ```
            
            ### Security Configuration
            ```java
            @Configuration
            @EnableWebSecurity
            public class SecurityConfig {
                
                @Bean
                public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
                    http
                        .csrf().disable()
                        .authorizeHttpRequests(auth -> auth
                            .requestMatchers("/api/public/**").permitAll()
                            .requestMatchers("/api/admin/**").hasRole("ADMIN")
                            .anyRequest().authenticated()
                        )
                        .sessionManagement(session -> 
                            session.sessionCreationPolicy(SessionCreationPolicy.STATELESS)
                        )
                        .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class);
                    
                    return http.build();
                }
            }
            ```
            
            ### JWT Token Generation
            ```java
            public String generateToken(UserDetails userDetails) {
                return Jwts.builder()
                    .setSubject(userDetails.getUsername())
                    .setIssuedAt(new Date())
                    .setExpiration(new Date(System.currentTimeMillis() + 86400000))
                    .signWith(SignatureAlgorithm.HS256, secretKey)
                    .compact();
            }
            ```
            
            ## Password Encoding
            Always use BCrypt for password hashing:
            ```java
            @Bean
            public PasswordEncoder passwordEncoder() {
                return new BCryptPasswordEncoder();
            }
            ```
            """);

        // Document 5: Microservices Patterns
        addDocument("microservices-patterns", """
            # Microservices Design Patterns
            
            ## Circuit Breaker Pattern
            Use Resilience4j for circuit breaker:
            ```java
            @CircuitBreaker(name = "userService", fallbackMethod = "fallbackGetUser")
            public User getUser(String id) {
                return restTemplate.getForObject(userServiceUrl + "/" + id, User.class);
            }
            
            public User fallbackGetUser(String id, Exception ex) {
                return new User(id, "Default User", "N/A");
            }
            ```
            
            ## Service Discovery with Eureka
            ```yaml
            eureka:
              client:
                serviceUrl:
                  defaultZone: http://localhost:8761/eureka/
              instance:
                preferIpAddress: true
            ```
            
            ## API Gateway Pattern
            Use Spring Cloud Gateway:
            ```yaml
            spring:
              cloud:
                gateway:
                  routes:
                    - id: user-service
                      uri: lb://USER-SERVICE
                      predicates:
                        - Path=/api/users/**
            ```
            
            ## Saga Pattern for Distributed Transactions
            - Use choreography (events) or orchestration (coordinator)
            - Implement compensating transactions for rollback
            - Use event sourcing for audit trail
            
            ## Best Practices
            - Design for failure
            - Implement health checks
            - Use correlation IDs for tracing
            - Implement proper logging
            """);

        System.out.println("✅ Loaded " + vectorStore.getDocumentCount() + " documents");
    }

    // Add custom document
    public void addDocument(String id, String content) {
        // Split into chunks if too large
        List<String> chunks = splitIntoChunks(content, 1000);

        if (chunks.size() == 1) {
            vectorStore.addDocument(id, content, "manual");
        } else {
            for (int i = 0; i < chunks.size(); i++) {
                vectorStore.addDocument(id + "-chunk-" + i, chunks.get(i), "manual");
            }
        }
    }

    // Simple chunking
    private List<String> splitIntoChunks(String content, int maxChunkSize) {
        List<String> chunks = new ArrayList<>();

        String[] paragraphs = content.split("\n\n");
        StringBuilder currentChunk = new StringBuilder();

        for (String para : paragraphs) {
            if (currentChunk.length() + para.length() > maxChunkSize && currentChunk.length() > 0) {
                chunks.add(currentChunk.toString().trim());
                currentChunk = new StringBuilder();
            }
            currentChunk.append(para).append("\n\n");
        }

        if (currentChunk.length() > 0) {
            chunks.add(currentChunk.toString().trim());
        }

        return chunks;
    }
}