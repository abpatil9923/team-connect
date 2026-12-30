package com.cdac.teamconnect.config;

import static org.springframework.http.HttpStatus.FORBIDDEN;
import static org.springframework.http.HttpStatus.UNAUTHORIZED;

import com.cdac.teamconnect.service.ConversationService;
import java.security.Principal;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

@Configuration
@EnableWebSocketMessageBroker
@RequiredArgsConstructor
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {
    private static final Pattern CONVERSATION_TOPIC =
            Pattern.compile("^/topic/conversation/(\\d+)(?:/typing|/pins)?$");

    private final JwtDecoder jwtDecoder;
    private final ConversationService conversations;

    @Value("${app.websocket.allowed-origins:http://localhost:4200,http://127.0.0.1:4200}")
    private String allowedOrigins;

    @Bean
    TaskScheduler webSocketHeartbeatScheduler() {
        ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();
        scheduler.setPoolSize(1);
        scheduler.setThreadNamePrefix("ws-heartbeat-");
        scheduler.initialize();
        return scheduler;
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/ws").setAllowedOriginPatterns(allowedOrigins.split(","));
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        registry.enableSimpleBroker("/topic")
                .setHeartbeatValue(new long[] { 10000, 10000 })
                .setTaskScheduler(webSocketHeartbeatScheduler());
        registry.setApplicationDestinationPrefixes("/app");
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(new ChannelInterceptor() {
            @Override
            public Message<?> preSend(Message<?> message, MessageChannel channel) {
                StompHeaderAccessor accessor =
                        MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
                if (accessor == null) return message;
                StompCommand command = accessor.getCommand();

                if (command == StompCommand.CONNECT || command == StompCommand.STOMP) {
                    String authorization = accessor.getFirstNativeHeader("Authorization");
                    if (authorization == null || !authorization.startsWith("Bearer ")) {
                        throw new ResponseStatusException(UNAUTHORIZED, "STOMP bearer token required");
                    }
                    var jwt = jwtDecoder.decode(authorization.substring(7));
                    String subject = jwt.getSubject();
                    accessor.setUser((Principal) () -> subject);
                } else if (command == StompCommand.SUBSCRIBE || command == StompCommand.SEND) {
                    Principal user = accessor.getUser();
                    if (user == null) {
                        throw new ResponseStatusException(UNAUTHORIZED, "Authenticated STOMP session required");
                    }
                    String destination = accessor.getDestination();
                    if (destination == null) {
                        throw new ResponseStatusException(FORBIDDEN, "Destination required");
                    }
                    Matcher topic = CONVERSATION_TOPIC.matcher(destination);
                    if (command == StompCommand.SUBSCRIBE && topic.matches()) {
                        conversations.requireMember(
                                Long.parseLong(topic.group(1)), Long.parseLong(user.getName()));
                    } else if (!isAllowed(command, destination)) {
                        throw new ResponseStatusException(FORBIDDEN, "Destination is not allowed");
                    }
                }
                return message;
            }
        });
    }

    private boolean isAllowed(StompCommand command, String destination) {
        if (command == StompCommand.SUBSCRIBE) return destination.equals("/topic/presence");
        return destination.equals("/app/message.send") || destination.equals("/app/message.typing");
    }
}