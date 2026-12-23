package com.agenticreporter.support;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.metadata.ChatGenerationMetadata;
import org.springframework.ai.chat.metadata.ChatResponseMetadata;
import org.springframework.ai.chat.metadata.DefaultUsage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;

/** Plays the model in tests: it always does what the script says, and it remembers what it was sent. */
public class ScriptedModel implements ChatModel {

    /** What the model does when it is called. */
    @FunctionalInterface
    public interface Turn {
        ChatResponse answer(Prompt prompt);
    }

    public record Call(String tool, String arguments) {
    }

    private static final JsonMapper JSON = JsonMapper.builder().enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS).build();

    private final List<Prompt> prompts = new CopyOnWriteArrayList<>();
    private final AtomicInteger calls = new AtomicInteger();
    private volatile List<Turn> script = List.of();
    private volatile Turn always;

    public void plays(Turn... turns) {
        prompts.clear();
        script = new CopyOnWriteArrayList<>(turns);
        always = null;
    }

    public void alwaysPlays(Turn turn) {
        prompts.clear();
        script = List.of();
        always = turn;
    }

    public List<Prompt> prompts() {
        return prompts;
    }

    /** Shows Spring AI that this model can call tools. */
    @Override
    public ChatOptions getOptions() {
        return ToolCallingChatOptions.builder().model("scripted").build();
    }

    @Override
    public ChatResponse call(Prompt prompt) {
        prompts.add(prompt);
        Turn turn = always != null ? always : script.isEmpty() ? null : script.removeFirst();
        if (turn == null) {
            throw new AssertionError("The script has no turn for call " + prompts.size());
        }
        return turn.answer(prompt);
    }

    // ------------------------------------------------------------------------------------------------ turns

    public static Turn calls(Call... tools) {
        return prompt -> {
            List<AssistantMessage.ToolCall> toolCalls = new ArrayList<>();
            for (int i = 0; i < tools.length; i++) {
                toolCalls.add(new AssistantMessage.ToolCall("call_" + prompt.getInstructions().size() + "_" + i, "function", tools[i].tool(), tools[i].arguments()));
            }
            return response(AssistantMessage.builder().content("").toolCalls(toolCalls).build(), "tool_use");
        };
    }

    public static Turn calls(String tool, String arguments) {
        return calls(new Call(tool, arguments));
    }

    public static Turn says(String text) {
        return prompt -> response(new AssistantMessage(text), "end_turn");
    }

    /** A text with figures of the last result. */
    public static Turn says(Function<JsonNode, String> text) {
        return prompt -> response(new AssistantMessage(text.apply(lastToolReply(prompt))), "end_turn");
    }

    public static Turn isCut() {
        return prompt -> response(new AssistantMessage("Sales were very"), "max_tokens");
    }

    public static Turn refuses() {
        return prompt -> response(new AssistantMessage("I"), "refusal");
    }

    public static Turn fails() {
        return prompt -> {
            throw new IllegalStateException("The provider does not answer");
        };
    }

    private static ChatResponse response(AssistantMessage message, String finishReason) {
        return new ChatResponse(List.of(new Generation(message, ChatGenerationMetadata.builder().finishReason(finishReason).build())),
                ChatResponseMetadata.builder().usage(new DefaultUsage(1_000, 100, 1_100, null, 5_000L, 500L)).build());
    }

    // ------------------------------------------------------------------------------------------------ what it was sent

    /** All answers of tools that a prompt contains, the oldest first. */
    public static List<JsonNode> toolReplies(Prompt prompt) {
        return prompt.getInstructions().stream().filter(ToolResponseMessage.class::isInstance).map(ToolResponseMessage.class::cast)
                .flatMap(message -> message.getResponses().stream()).map(reply -> JSON.readTree(reply.responseData())).toList();
    }

    public static JsonNode lastToolReply(Prompt prompt) {
        return toolReplies(prompt).getLast();
    }

    /** The guide and the part about the business. */
    public static String systemText(Prompt prompt) {
        return String.join("\n\n", prompt.getInstructions().stream().filter(message -> message.getMessageType() == MessageType.SYSTEM).map(Message::getText).toList());
    }
}
