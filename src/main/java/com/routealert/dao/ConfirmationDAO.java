package com.routealert.dao;

import com.routealert.enums.ConfirmationStatus;
import com.routealert.exceptions.DatabaseOperationException;
import com.routealert.interfaces.CrudRepository;
import com.routealert.model.Confirmation;
import org.springframework.stereotype.Repository;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * JDBC DAO for community confirmations and inaccuracy flags.
 */
@Repository
public class ConfirmationDAO implements CrudRepository<Confirmation, Long> {

    private final DatabaseConnection db;

    public ConfirmationDAO(DatabaseConnection db) {
        this.db = db;
    }

    @Override
    public Confirmation save(Confirmation confirmation) {
        try (Connection conn = db.getConnection()) {
            return save(conn, confirmation);
        } catch (SQLException ex) {
            throw new DatabaseOperationException("Failed to record community confirmation.", ex);
        }
    }

    public Confirmation save(Connection conn, Confirmation confirmation) throws SQLException {
        String sql = "INSERT INTO confirmations (user_id, event_id, confirmation_status) VALUES (?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, confirmation.getUserId());
            ps.setLong(2, confirmation.getEventId());
            ps.setString(3, confirmation.getConfirmationStatus().name());
            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    confirmation.setConfirmationId(keys.getLong(1));
                }
            }
            return confirmation;
        }
    }

    @Override
    public Optional<Confirmation> findById(Long confirmationId) {
        String sql = "SELECT confirmation_id, user_id, event_id, confirmation_status, created_at FROM confirmations WHERE confirmation_id = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, confirmationId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        } catch (SQLException ex) {
            throw new DatabaseOperationException("Failed to find confirmation.", ex);
        }
    }

    public Optional<Confirmation> findByUserAndEvent(Long userId, Long eventId) {
        String sql = "SELECT confirmation_id, user_id, event_id, confirmation_status, created_at FROM confirmations WHERE user_id = ? AND event_id = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, userId);
            ps.setLong(2, eventId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        } catch (SQLException ex) {
            throw new DatabaseOperationException("Failed to check user confirmation.", ex);
        }
    }

    public int countByEventAndStatus(Long eventId, ConfirmationStatus status) {
        String sql = "SELECT COUNT(*) FROM confirmations WHERE event_id = ? AND confirmation_status = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, eventId);
            ps.setString(2, status.name());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        } catch (SQLException ex) {
            throw new DatabaseOperationException("Failed to count event confirmations.", ex);
        }
    }

    public int countDistinctFlaggedEvents() {
        String sql = "SELECT COUNT(DISTINCT event_id) FROM confirmations WHERE confirmation_status = 'FLAGGED'";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        } catch (SQLException ex) {
            throw new DatabaseOperationException("Failed to count flagged events.", ex);
        }
    }

    @Override
    public List<Confirmation> findAll() {
        String sql = "SELECT confirmation_id, user_id, event_id, confirmation_status, created_at FROM confirmations ORDER BY created_at DESC";
        List<Confirmation> list = new ArrayList<>();
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapRow(rs));
            }
            return list;
        } catch (SQLException ex) {
            throw new DatabaseOperationException("Failed to load confirmations.", ex);
        }
    }

    @Override
    public boolean update(Confirmation confirmation) {
        String sql = "UPDATE confirmations SET confirmation_status = ? WHERE confirmation_id = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, confirmation.getConfirmationStatus().name());
            ps.setLong(2, confirmation.getConfirmationId());
            return ps.executeUpdate() > 0;
        } catch (SQLException ex) {
            throw new DatabaseOperationException("Failed to update confirmation.", ex);
        }
    }

    @Override
    public boolean deleteById(Long confirmationId) {
        String sql = "DELETE FROM confirmations WHERE confirmation_id = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, confirmationId);
            return ps.executeUpdate() > 0;
        } catch (SQLException ex) {
            throw new DatabaseOperationException("Failed to delete confirmation.", ex);
        }
    }

    private Confirmation mapRow(ResultSet rs) throws SQLException {
        Confirmation c = new Confirmation();
        c.setConfirmationId(rs.getLong("confirmation_id"));
        c.setUserId(rs.getLong("user_id"));
        c.setEventId(rs.getLong("event_id"));
        c.setConfirmationStatus(ConfirmationStatus.valueOf(rs.getString("confirmation_status")));
        Timestamp createdTs = rs.getTimestamp("created_at");
        if (createdTs != null) c.setCreatedAt(createdTs.toLocalDateTime());
        return c;
    }
}
