package com.provena.runtime.notice.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

/** Sends plain emails. */
@Component
public class MailClient {

  private final JavaMailSender sender;
  private final String from;

  public MailClient(JavaMailSender sender, @Value("${provena.mail-from}") String from) {
    this.sender = sender;
    this.from = from;
  }

  public void send(String to, String subject, String text) {
    SimpleMailMessage mail = new SimpleMailMessage();
    mail.setFrom(from);
    mail.setTo(to);
    // A line break in a subject could add headers of its own.
    mail.setSubject(subject.replaceAll("[\\r\\n]+", " "));
    mail.setText(text);
    sender.send(mail);
  }
}
