package com.portfolio.alert.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * RabbitMQ exchange, queue, and JSON message converter configuration for threshold email alerts.
 */
@Configuration
public class RabbitMqConfig {

    @Value("${app.rabbitmq.exchange:portfolio.alert.exchange}")
    private String exchangeName;

    @Value("${app.rabbitmq.queue:portfolio.alert.email.queue}")
    private String queueName;

    @Value("${app.rabbitmq.routing-key:portfolio.alert.email}")
    private String routingKey;

    @Bean
    public DirectExchange alertExchange() {
        return new DirectExchange(exchangeName, true, false);
    }

    @Bean
    public Queue alertEmailQueue() {
        return QueueBuilder.durable(queueName).build();
    }

    @Bean
    public Binding alertEmailBinding(Queue alertEmailQueue, DirectExchange alertExchange) {
        return BindingBuilder.bind(alertEmailQueue).to(alertExchange).with(routingKey);
    }

    @Bean
    public MessageConverter jacksonMessageConverter(ObjectMapper objectMapper) {
        return new Jackson2JsonMessageConverter(objectMapper);
    }

    @Bean
    public RabbitTemplate rabbitTemplate(ConnectionFactory connectionFactory, MessageConverter jacksonMessageConverter) {
        RabbitTemplate template = new RabbitTemplate(connectionFactory);
        template.setMessageConverter(jacksonMessageConverter);
        return template;
    }
}
