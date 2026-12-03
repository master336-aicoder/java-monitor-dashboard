package com.gien.monitor.alert.notify;

import com.gien.monitor.dao.entity.AlertEvent;
import com.gien.monitor.dao.entity.NotifyChannel;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class EmailSender implements ChannelSender {

    private final JavaMailSender mailSender;

    public EmailSender(ObjectProvider<JavaMailSender> provider) {
        this.mailSender = provider.getIfAvailable();
    }

    @Override
    public String type() {
        return "EMAIL";
    }

    @Override
    public void send(NotifyChannel channel, AlertEvent event, String subject, String content) {
        if (mailSender == null) {
            throw new IllegalStateException("mail sender is not configured");
        }
        String receivers = channel.getConfig();
        if (receivers == null || receivers.isBlank()) {
            throw new IllegalStateException("email receivers are not configured");
        }
        SimpleMailMessage message = new SimpleMailMessage();
        message.setTo(receivers.split("[,;]"));
        message.setSubject(subject);
        message.setText(content);
        mailSender.send(message);
    }
}