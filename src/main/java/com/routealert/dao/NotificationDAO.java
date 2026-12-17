package com.routealert.dao;

import com.routealert.exceptions.DatabaseOperationException;
import com.routealert.interfaces.CrudRepository;
import com.routealert.model.Notification;
import org.springframework.stereotype.Repository;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * JDBC DAO for user {@link Notification} records.
 */
@Repository
public class NotificationDAO implements CrudRepository<Notification, Long> {

    private final DatabaseConnection db;

    public NotificationDAO(DatabaseConnection db) {
        this.db = db;
    }

    @Override
    public Notification save(Notification notification) {
        try (Connection conn = db.getConnection()) {
            return save(conn, notification);
        } catch (SQLException ex) {
            throw new DatabaseOperationException("Failed to save notification.", ex);
        }
    }

    public Notification save(Connection conn, Notification notification) throws SQLException {
        String sql = "INSERT INTO notifications (user_id, message, is_read) VALUES (?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, notification.getUserId());
            ps.setString(2, notification.getMessage());
            ps.setBoolean(3, notification.isRead());
            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    notification.setNotificationId(keys.getLong(1));
                }
            }
            return notification;
        }
    }

    @Override
    public Optional<Notification> findById(Long notificationId) {
        String sql = "SELECT notification_id, user_id, message, is_read, created_at FROM notifications WHERE notification_id = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, notificationId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        } catch (SQLException ex) {
            throw new DatabaseOperationException("Failed to find notification.", ex);
        }
    }

    public List<Notification> findByUserId(Long userId) {
        String sql = "SELECT notification_id, user_id, message, is_read, created_at FROM notifications WHERE user_id = ? ORDER BY created_at DESC LIMIT 25";
        List<Notification> list = new ArrayList<>();
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
            return list;
        } catch (SQLException ex) {
            throw new DatabaseOperationException("Failed to load user notifications.", ex);
        }
    }

    public int countUnreadForUser(Long userId) {
        String sql = "SELECT COUNT(*) FROM notifications WHERE user_id = ? AND is_read = FALSE";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        } catch (SQLException ex) {
            throw new DatabaseOperationException("Failed to count unread notifications.", ex);
        }
    }

    public void markAllReadForUser(Long userId) {
        String sql = "UPDATE notifications SET is_read = TRUE WHERE user_id = ? AND is_read = FALSE";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, userId);
            ps.executeUpdate();
        } catch (SQLException ex) {
            throw new DatabaseOperationException("Failed to mark notifications read.", ex);
        }
    }

    @Override
    public List<Notification> findAll() {
        String sql = "SELECT notification_id, user_id, message, is_read, created_at FROM notifications ORDER BY created_at DESC";
        List<Notification> list = new ArrayList<>();
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapRow(rs));
            }
            return list;
        } catch (SQLException ex) {
            throw new DatabaseOperationException("Failed to list notifications.", ex);
        }
    }

    @Override
    public boolean update(Notification notification) {
        String sql = "UPDATE notifications SET message = ?, is_read = ? WHERE notification_id = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, notification.getMessage());
            ps.setBoolean(2, notification.isRead());
            ps.setLong(3, notification.getNotificationId());
            return ps.executeUpdate() > 0;
        } catch (SQLException ex) {
            throw new DatabaseOperationException("Failed to update notification.", ex);
        }
    }

    @Override
    public boolean deleteById(Long notificationId) {
        String sql = "DELETE FROM notifications WHERE notification_id = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, notificationId);
            return ps.executeUpdate() > 0;
        } catch (SQLException ex) {
            throw new DatabaseOperationException("Failed to delete notification.", ex);
        }
    }

    private Notification mapRow(ResultSet rs) throws SQLException {
        Notification n = new Notification();
        n.setNotificationId(rs.getLong("notification_id"));
        n.setUserId(rs.getLong("user_id"));
        n.setMessage(rs.getString("message"));
        n.setRead(rs.getBoolean("is_read"));
        Timestamp createdTs = rs.getTimestamp("created_at");
        if (createdTs != null) n.setCreatedAt(createdTs.toLocalDateTime());
        return n;
    }
}
