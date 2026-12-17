package com.routealert.dao;

import com.routealert.exceptions.DatabaseOperationException;
import com.routealert.interfaces.CrudRepository;
import com.routealert.model.EventImage;
import org.springframework.stereotype.Repository;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * JDBC DAO for {@link EventImage} metadata linked to reported events.
 */
@Repository
public class EventImageDAO implements CrudRepository<EventImage, Long> {

    private final DatabaseConnection db;

    public EventImageDAO(DatabaseConnection db) {
        this.db = db;
    }

    @Override
    public EventImage save(EventImage image) {
        try (Connection conn = db.getConnection()) {
            return save(conn, image);
        } catch (SQLException ex) {
            throw new DatabaseOperationException("Failed to save event image.", ex);
        }
    }

    public EventImage save(Connection conn, EventImage image) throws SQLException {
        String sql = "INSERT INTO event_images (event_id, image_path) VALUES (?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, image.getEventId());
            ps.setString(2, image.getImagePath());
            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    image.setImageId(keys.getLong(1));
                }
            }
            return image;
        }
    }

    @Override
    public Optional<EventImage> findById(Long imageId) {
        String sql = "SELECT image_id, event_id, image_path, uploaded_at FROM event_images WHERE image_id = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, imageId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        } catch (SQLException ex) {
            throw new DatabaseOperationException("Failed to find event image.", ex);
        }
    }

    public List<EventImage> findByEventId(Long eventId) {
        String sql = "SELECT image_id, event_id, image_path, uploaded_at FROM event_images WHERE event_id = ? ORDER BY uploaded_at DESC";
        List<EventImage> list = new ArrayList<>();
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, eventId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
            return list;
        } catch (SQLException ex) {
            throw new DatabaseOperationException("Failed to load event images.", ex);
        }
    }

    @Override
    public List<EventImage> findAll() {
        String sql = "SELECT image_id, event_id, image_path, uploaded_at FROM event_images ORDER BY uploaded_at DESC";
        List<EventImage> list = new ArrayList<>();
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapRow(rs));
            }
            return list;
        } catch (SQLException ex) {
            throw new DatabaseOperationException("Failed to list event images.", ex);
        }
    }

    @Override
    public boolean update(EventImage image) {
        String sql = "UPDATE event_images SET image_path = ? WHERE image_id = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, image.getImagePath());
            ps.setLong(2, image.getImageId());
            return ps.executeUpdate() > 0;
        } catch (SQLException ex) {
            throw new DatabaseOperationException("Failed to update event image.", ex);
        }
    }

    @Override
    public boolean deleteById(Long imageId) {
        String sql = "DELETE FROM event_images WHERE image_id = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, imageId);
            return ps.executeUpdate() > 0;
        } catch (SQLException ex) {
            throw new DatabaseOperationException("Failed to delete event image.", ex);
        }
    }

    private EventImage mapRow(ResultSet rs) throws SQLException {
        EventImage img = new EventImage();
        img.setImageId(rs.getLong("image_id"));
        img.setEventId(rs.getLong("event_id"));
        img.setImagePath(rs.getString("image_path"));
        Timestamp uploadedTs = rs.getTimestamp("uploaded_at");
        if (uploadedTs != null) img.setUploadedAt(uploadedTs.toLocalDateTime());
        return img;
    }
}
