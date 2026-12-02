package br.com.devgui.asyncnotificationservice.infrastructure.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    public static final String EXCHANGE_NAME = "notification_exchange";
    public static final String QUEUE_NAME = "notification_queue";
    public static final String ROUTING_KEY = "notification_send";

    public static final String DEAD_LETTER_EXCHANGE_NAME = "notification_dl_exchange";
    public static final String DEAD_LETTER_QUEUE_NAME = "notification_dl_queue";
    public static final String DEAD_LETTER_ROUTING_KEY = "notification_dl";

    public static final String RETRY_QUEUE_NAME = "notification_retry_queue";
    public static final String RETRY_ROUTING_KEY = "notification_retry";

    @Bean
    public DirectExchange exchange() {
        return new DirectExchange(EXCHANGE_NAME);
    }

    @Bean DirectExchange dlExchange(){
        return new DirectExchange(DEAD_LETTER_EXCHANGE_NAME);
    }

    @Bean
    public Queue queue() {
        return QueueBuilder.durable(QUEUE_NAME)
                .deadLetterExchange(DEAD_LETTER_EXCHANGE_NAME)
                .deadLetterRoutingKey(DEAD_LETTER_ROUTING_KEY)
                .build();
    }

    @Bean
    public Queue dlQueue(){
        return new Queue(DEAD_LETTER_QUEUE_NAME, true);
    }

    @Bean
    public Queue retryQueue(){
        return QueueBuilder.durable(RETRY_QUEUE_NAME)
                .deadLetterExchange(EXCHANGE_NAME)
                .deadLetterRoutingKey(ROUTING_KEY)
                .build();
    }

    @Bean
    public Binding binding() {
        return BindingBuilder.bind(queue()).to(exchange()).with(ROUTING_KEY);
    }

    @Bean
    public Binding dlBinding(){
        return BindingBuilder.bind(dlQueue()).to(dlExchange()).with(DEAD_LETTER_ROUTING_KEY);
    }

    @Bean
    public Binding retryBinding(){
        return BindingBuilder.bind(retryQueue()).to(exchange()).with(RETRY_ROUTING_KEY);
    }

    @Bean
    public MessageConverter messageConverter() {
        return new JacksonJsonMessageConverter();
    }
}
