package com.routealert.service;

import com.routealert.dao.NotificationDAO;
import com.routealert.model.Notification;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Manages in-app user notifications for report verification and resolution updates.
 */
@Service
public class NotificationService {

    private final NotificationDAO notificationDAO;

    public NotificationService(NotificationDAO notificationDAO) {
        this.notificationDAO = notificationDAO;
    }

    public List<Notification> getUserNotifications(Long userId) {
        return notificationDAO.findByUserId(userId);
    }

    public int getUnreadCount(Long userId) {
        return notificationDAO.countUnreadForUser(userId);
    }

    public void markAllAsRead(Long userId) {
        notificationDAO.markAllReadForUser(userId);
    }
}
