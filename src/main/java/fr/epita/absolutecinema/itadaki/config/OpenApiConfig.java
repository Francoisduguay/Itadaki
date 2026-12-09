package fr.epita.absolutecinema.itadaki.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    OpenAPI itadakiOpenApi(@Value("${spring.ai.ollama.chat.model}") String model) {
        return new OpenAPI().info(new Info()
                .title("Itadaki API")
                .version("0.0.1")
                .description("""
                        Itadaki (いただき) - nutrition POC built with Spring AI.

                        Upload a photo of your plate: a local multimodal model (Ollama, `%s`) names the dish, \
                        lists the ingredients and estimates carbohydrates, proteins, fats and calories. \
                        If the analysis is wrong, tell the AI what it missed to get a second analysis, \
                        or correct the values by hand. Every photo and analysis is kept in the history.
                        """.formatted(model)));
    }
}
