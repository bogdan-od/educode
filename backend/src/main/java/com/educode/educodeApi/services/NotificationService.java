package com.educode.educodeApi.services;

import com.educode.educodeApi.DTO.notification.NotificationPullDTO;
import com.educode.educodeApi.enums.NotificationLevel;
import com.educode.educodeApi.models.Notification;
import com.educode.educodeApi.models.User;
import com.educode.educodeApi.repositories.NotificationRepository;
import com.educode.educodeApi.utils.TextUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final NotificationRepository notificationRepository;

    public NotificationService(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    @Async
    public void send(User user, String title, String message, NotificationLevel notificationLevel) {
        log.info("Saving notification for user {} @{}: \"{}\"", user.getId(), user.getLogin(), TextUtils.ellipsize(title, 30));
        notificationRepository.save(new Notification(user, title, message, notificationLevel));
    }

    public NotificationPullDTO pullUnseenCount(User user) {
        return new NotificationPullDTO(
                notificationRepository.countUnreadInfo(user),
                notificationRepository.countUnreadWarn(user),
                notificationRepository.countUnreadCritical(user)
        );
    }

    public Page<Notification> findByUserAndMarkSeen(Pageable pageable, User user) {
        Page<Notification> page = notificationRepository.findAllByUser(pageable, user);

        if (!page.hasContent()) {
            return page;
        }

        List<Long> ids = page.stream().map(Notification::getId).toList();
        notificationRepository.markSeenByIds(ids);

        List<Notification> updatedContent = page.getContent().stream()
                .peek(n -> n.setSeen(true))
                .toList();
        return new PageImpl<>(updatedContent, pageable, page.getTotalElements());
    }
}
