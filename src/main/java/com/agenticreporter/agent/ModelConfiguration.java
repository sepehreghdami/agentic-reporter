package com.agenticreporter.agent;

import com.anthropic.models.messages.OutputConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.anthropic.AnthropicCacheOptions;
import org.springframework.ai.anthropic.AnthropicCacheStrategy;
import org.springframework.ai.anthropic.AnthropicChatOptions;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** The only place that knows the provider. Another model needs other properties, and here other options for caching. */
@Configuration(proxyBeanMethods = false)
class ModelConfiguration {

    private static final Logger log = LoggerFactory.getLogger(ModelConfiguration.class);

    @Bean
    ChatClient reportChatClient(ChatClient.Builder builder, ChatModel model, ModelProperties properties, @Value("${spring.ai.anthropic.api-key:}") String apiKey) {
        if (model.getOptions() instanceof AnthropicChatOptions options) {
            if (apiKey.isBlank()) {
                log.warn("There is no ANTHROPIC_API_KEY. Questions that need the model will fail. The reports and the quick questions work without it");
            }
            builder.defaultOptions(options.mutate()
                    .effort(OutputConfig.Effort.of(properties.effort()))
                    .cacheOptions(AnthropicCacheOptions.builder()
                            .strategy(AnthropicCacheStrategy.CONVERSATION_HISTORY)      // the list of tools, the guide and the steps of this question
                            .multiBlockSystemCaching(true)                               // the fixed part of the guide on its own: it is the same for every business
                            .cacheToolResults(true)                                      // earlier results are read from the cache in every round
                            .build()));
        }
        return builder.build();
    }
}
