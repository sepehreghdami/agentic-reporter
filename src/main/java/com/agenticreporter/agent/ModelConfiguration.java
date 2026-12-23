package com.agenticreporter.agent;

import com.anthropic.models.messages.OutputConfig;
import org.springframework.ai.anthropic.AnthropicCacheOptions;
import org.springframework.ai.anthropic.AnthropicCacheStrategy;
import org.springframework.ai.anthropic.AnthropicChatOptions;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** The only place that knows the provider. Another model needs other properties, and here other options for caching. */
@Configuration(proxyBeanMethods = false)
class ModelConfiguration {

    @Bean
    ChatClient reportChatClient(ChatClient.Builder builder, ChatModel model, ModelProperties properties) {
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
