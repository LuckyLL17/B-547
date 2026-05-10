package com.spchat;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * SPChat 实时聊天室应用主类
 * 
 * @author SPChat Team
 * @version 1.0.0
 */
@SpringBootApplication
public class SpChatApplication {

    public static void main(String[] args) {
        SpringApplication.run(SpChatApplication.class, args);
        System.out.println("\n" +
                "========================================\n" +
                "  SPChat Backend Started Successfully\n" +
                "========================================\n" +
                "  WebSocket Endpoint: ws://localhost:8080/ws\n" +
                "  Health Check: http://localhost:8080/actuator/health\n" +
                "========================================\n");
    }
}
