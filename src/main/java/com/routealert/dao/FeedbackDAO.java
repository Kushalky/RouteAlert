package com.routealert.dao;

import com.routealert.enums.FeedbackType;
import com.routealert.exceptions.DatabaseOperationException;
import com.routealert.model.Feedback;
import org.springframework.stereotype.Repository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

/**
 * JDBC DAO for persisting and querying user feedback across all channels.
 */
@Repository
public class FeedbackDAO {

    private final DatabaseConnection db;

    public FeedbackDAO(DatabaseConnection db) {
        this.db = db;
    }

    public Feedback save(Feedback feedback) {
        try (Connection conn = db.getConnection()) {
            return save(conn, feedback);
        } catch (SQLException ex) {
            throw new DatabaseOperationException("Failed to save feedback.", ex);
        }
    }

    public Feedback save(Connection conn, Feedback feedback) throws SQLException {
        String sql = """
                INSERT INTO feedback (
                    user_id, visitor_token, feedback_type, rating, category,
                    choice_value, comment_text, target_ref, event_id, dedup_key
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            if (feedback.getUserId() != null) {
                ps.setLong(1, feedback.getUserId());
            } else {
                ps.setNull(1, Types.BIGINT);
            }
            ps.setString(2, feedback.getVisitorToken());
            ps.setString(3, feedback.getFeedbackType().name());
            if (feedback.getRating() != null) {
                ps.setInt(4, feedback.getRating());
            } else {
                ps.setNull(4, Types.INTEGER);
            }
            ps.setString(5, feedback.getCategory());
            ps.setString(6, feedback.getChoiceValue());
            ps.setString(7, feedback.getCommentText());
            ps.setString(8, feedback.getTargetRef());
            if (feedback.getEventId() != null) {
                ps.setLong(9, feedback.getEventId());
            } else {
                ps.setNull(9, Types.BIGINT);
            }
            ps.setString(10, feedback.getDedupKey());
            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    feedback.setFeedbackId(keys.getLong(1));
                }
            }
            return feedback;
        }
    }

    public boolean existsByDedupKey(String dedupKey) {
        if (dedupKey == null || dedupKey.isBlank()) {
            return false;
        }
        String sql = "SELECT 1 FROM feedback WHERE dedup_key = ? LIMIT 1";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, dedupKey);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException ex) {
            throw new DatabaseOperationException("Failed to verify duplicate feedback.", ex);
        }
    }

    public List<Feedback> findAll() {
        String sql = """
                SELECT f.feedback_id, f.user_id, f.visitor_token, u.full_name AS submitter_name,
                       f.feedback_type, f.rating, f.category, f.choice_value, f.comment_text,
                       f.target_ref, f.event_id, f.dedup_key, f.created_at
                FROM feedback f
                LEFT JOIN users u ON f.user_id = u.user_id
                ORDER BY f.created_at DESC
                """;
        List<Feedback> list = new ArrayList<>();
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapRow(rs));
            }
            return list;
        } catch (SQLException ex) {
            throw new DatabaseOperationException("Failed to load feedback entries.", ex);
        }
    }

    private Feedback mapRow(ResultSet rs) throws SQLException {
        Feedback f = new Feedback();
        f.setFeedbackId(rs.getLong("feedback_id"));
        long uid = rs.getLong("user_id");
        if (!rs.wasNull()) {
            f.setUserId(uid);
        }
        f.setVisitorToken(rs.getString("visitor_token"));
        f.setSubmitterName(rs.getString("submitter_name"));
        f.setFeedbackType(FeedbackType.valueOf(rs.getString("feedback_type")));
        int ratingVal = rs.getInt("rating");
        if (!rs.wasNull()) {
            f.setRating(ratingVal);
        }
        f.setCategory(rs.getString("category"));
        f.setChoiceValue(rs.getString("choice_value"));
        f.setCommentText(rs.getString("comment_text"));
        f.setTargetRef(rs.getString("target_ref"));
        long eid = rs.getLong("event_id");
        if (!rs.wasNull()) {
            f.setEventId(eid);
        }
        f.setDedupKey(rs.getString("dedup_key"));
        Timestamp ts = rs.getTimestamp("created_at");
        if (ts != null) {
            f.setCreatedAt(ts.toLocalDateTime());
        }
        return f;
    }
}
