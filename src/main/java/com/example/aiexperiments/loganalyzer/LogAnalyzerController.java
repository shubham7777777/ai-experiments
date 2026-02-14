package com.example.aiexperiments.loganalyzer;

import com.example.aiexperiments.loganalyzer.LogAnalyzerModels.*;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/logs")
public class LogAnalyzerController {

    private final LogAnalyzerService analyzerService;
    private final CodeContextStore codeContextStore;

    public LogAnalyzerController(LogAnalyzerService analyzerService,
                                 CodeContextStore codeContextStore) {
        this.analyzerService = analyzerService;
        this.codeContextStore = codeContextStore;
    }

    @GetMapping("/health")
    public String health() {
        return "Log Analyzer is ready! Code files indexed: " +
                codeContextStore.getAllFiles().size();
    }

    // Main analysis endpoint
    @PostMapping("/analyze")
    public AnalysisResult analyze(@RequestBody AnalyzeRequest request) {
        return analyzerService.analyze(request);
    }

    // Quick analyze with just stack trace
    @PostMapping("/analyze/quick")
    public AnalysisResult quickAnalyze(@RequestBody QuickAnalyzeRequest request) {
        return analyzerService.analyze(new AnalyzeRequest(
                request.stackTrace(),
                "MyApp",
                "production",
                null
        ));
    }

    // List indexed code files
    @GetMapping("/codebase")
    public Map<String, Object> listCodebase() {
        List<String> files = codeContextStore.getAllFiles().stream()
                .map(CodeFile::filePath)
                .toList();

        return Map.of(
                "totalFiles", files.size(),
                "files", files
        );
    }

    // Sample errors for testing
    @GetMapping("/samples")
    public Map<String, String> getSampleErrors() {
        return Map.of(
                "nullPointer", SAMPLE_NPE,
                "connectionTimeout", SAMPLE_CONNECTION_TIMEOUT,
                "kafkaError", SAMPLE_KAFKA_ERROR,
                "outOfMemory", SAMPLE_OOM
        );
    }

    // Test with sample error
    @GetMapping("/test/{errorType}")
    public AnalysisResult testWithSample(@PathVariable String errorType) {
        String stackTrace = switch (errorType) {
            case "npe" -> SAMPLE_NPE;
            case "connection" -> SAMPLE_CONNECTION_TIMEOUT;
            case "kafka" -> SAMPLE_KAFKA_ERROR;
            case "oom" -> SAMPLE_OOM;
            default -> SAMPLE_NPE;
        };

        return analyzerService.analyze(new AnalyzeRequest(
                stackTrace,
                "TestApp",
                "production",
                "Testing " + errorType + " error"
        ));
    }

    // Sample stack traces
    private static final String SAMPLE_NPE = """
        java.lang.NullPointerException: Cannot invoke method on null object
            at com.example.service.UserService.getUser(UserService.java:18)
            at com.example.controller.UserController.findUser(UserController.java:23)
            at sun.reflect.NativeMethodAccessorImpl.invoke0(Native Method)
            at org.springframework.web.servlet.FrameworkServlet.service(FrameworkServlet.java:897)
            at org.apache.catalina.core.ApplicationFilterChain.doFilter(ApplicationFilterChain.java:166)
        Caused by: User with ID 12345 not found in database
        """;

    private static final String SAMPLE_CONNECTION_TIMEOUT = """
        com.mysql.cj.jdbc.exceptions.CommunicationsException: Communications link failure
        The last packet sent successfully to the server was 0 milliseconds ago.
            at com.mysql.cj.jdbc.ConnectionImpl.createNewIO(ConnectionImpl.java:836)
            at com.mysql.cj.jdbc.ConnectionImpl.<init>(ConnectionImpl.java:456)
            at com.example.config.DatabaseConfig.dataSource(DatabaseConfig.java:25)
            at org.springframework.beans.factory.support.AbstractBeanFactory.getBean(AbstractBeanFactory.java:208)
        Caused by: java.net.ConnectException: Connection timed out (Connection timed out)
            at java.net.Socket.connect(Socket.java:591)
        """;

    private static final String SAMPLE_KAFKA_ERROR = """
        org.apache.kafka.common.errors.SerializationException: Error deserializing message
            at org.apache.kafka.common.serialization.Deserializer.deserialize(Deserializer.java:73)
            at com.example.kafka.KafkaEventConsumer.handleOrderEvent(KafkaEventConsumer.java:24)
            at org.springframework.kafka.listener.KafkaMessageListenerContainer.doInvokeListener(KafkaMessageListenerContainer.java:2067)
        Caused by: com.fasterxml.jackson.databind.exc.UnrecognizedPropertyException: 
            Unrecognized field "orderStatus" (class com.example.model.OrderEvent)
        """;

    private static final String SAMPLE_OOM = """
        java.lang.OutOfMemoryError: Java heap space
            at java.util.Arrays.copyOf(Arrays.java:3210)
            at java.util.ArrayList.grow(ArrayList.java:265)
            at com.example.service.ReportService.generateLargeReport(ReportService.java:89)
            at com.example.controller.ReportController.downloadReport(ReportController.java:34)
            at org.springframework.web.servlet.FrameworkServlet.service(FrameworkServlet.java:897)
        """;
}

record QuickAnalyzeRequest(String stackTrace) {}