package com.companywe.communitydr.api.config;

import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.data.redis.connection.RedisPassword;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;

/** commons-redis 는 주소와 포트만 읽으므로 접속이 만들어지기 전에 DB 번호와 비밀번호를 넣는다 (운영은 기존 서비스와 같은 Redis 를 쓴다) */
@Configuration
public class RedisDatabaseConfig {

    @Bean
    public static BeanPostProcessor redisDatabasePostProcessor(Environment env) {
        return new BeanPostProcessor() {
            @Override
            public Object postProcessBeforeInitialization(Object bean, String beanName) {
                if (bean instanceof LettuceConnectionFactory factory) {
                    RedisStandaloneConfiguration config = factory.getStandaloneConfiguration();
                    config.setDatabase(env.getProperty("spring.data.redis.database", Integer.class, 0));
                    config.setPassword(RedisPassword.of(env.getProperty("spring.data.redis.password", "")));
                }
                return bean;
            }
        };
    }
}
