package com.educode.educodeApi.services;

import com.educode.educodeApi.events.NotificationEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

@Component
public class NotificationEventListener {

    private final NotificationService notificationService;

    public NotificationEventListener(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @Async
    @EventListener
    public void handleNotificationEvent(NotificationEvent event) {
        notificationService.send(event.getUser(), event.getTitle(), event.getMessage(), event.getLevel());
    }
}
