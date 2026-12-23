package com.agenticreporter.agent;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.ToolCallingAdvisor;
import org.springframework.ai.chat.client.advisor.api.CallAdvisor;
import org.springframework.ai.chat.client.advisor.api.CallAdvisorChain;

/** Stands inside the loop, around every single call of the model. Its order puts it behind the advisor that runs the tools. */
final class BudgetAdvisor implements CallAdvisor {

    private static final Logger log = LoggerFactory.getLogger(BudgetAdvisor.class);

    private final Run run;

    BudgetAdvisor(Run run) {
        this.run = run;
    }

    @Override
    public ChatClientResponse adviseCall(ChatClientRequest request, CallAdvisorChain chain) {
        run.checkBeforeModelCall();
        run.rememberMessages(request.prompt().getInstructions());
        run.budget().countModelCall();
        ChatClientResponse response;
        try {
            response = chain.nextCall(request);
        } catch (RuntimeException e) {
            run.checkBeforeModelCall();                                 // the timer may have interrupted this call
            log.warn("The model did not answer in run {}", run.id(), e);
            throw new ModelUnavailable(e);
        }
        if (response.chatResponse() != null) {
            run.budget().add(response.chatResponse().getMetadata().getUsage());
        }
        return response;
    }

    @Override
    public int getOrder() {
        return ToolCallingAdvisor.DEFAULT_ORDER + 100;
    }

    @Override
    public String getName() {
        return "budget";
    }
}
