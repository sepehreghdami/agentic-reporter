package com.agenticreporter.conversation;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

/** @param keep how long questions and answers stay after a conversation was last used */
@ConfigurationProperties("reporter.conversations")
record ConversationProperties(@DefaultValue("365d") Duration keep) {
}
