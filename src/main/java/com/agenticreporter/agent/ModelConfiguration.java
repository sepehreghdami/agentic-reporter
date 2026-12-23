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

/** The only place that knows a provider. Anthropic needs options that have no property. OpenAI needs none: it caches by itself. */
@Configuration(proxyBeanMethods = false)
class ModelConfiguration {

    private static final Logger log = LoggerFactory.getLogger(ModelConfiguration.class);
    private static final String NO_KEY = "no-key";                               // the default in application.yml

    @Bean
    ChatClient reportChatClient(ChatClient.Builder builder, ChatModel model, ModelProperties properties,
                                @Value("${spring.ai.${spring.ai.model.chat}.api-key:}") String apiKey) {
        if (apiKey.equals(NO_KEY)) {
            log.warn("There is no key for the model. Questions that need it will fail. The reports and the quick questions work without it");
        }
        if (model.getOptions() instanceof AnthropicChatOptions options) {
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
