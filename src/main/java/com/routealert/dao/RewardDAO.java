package com.routealert.dao;

import com.routealert.enums.RewardActionType;
import com.routealert.exceptions.DatabaseOperationException;
import com.routealert.model.RewardTransaction;
import org.springframework.stereotype.Repository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

/**
 * JDBC DAO for immutable reward ledger entries and duplicate-reward checks.
 */
@Repository
public class RewardDAO {

    private final DatabaseConnection db;

    public RewardDAO(DatabaseConnection db) {
        this.db = db;
    }

    public boolean existsByReferenceKey(Connection conn, String referenceKey) throws SQLException {
        String sql = "SELECT 1 FROM reward_transactions WHERE reference_key = ? LIMIT 1";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, referenceKey);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public RewardTransaction save(Connection conn, RewardTransaction tx) throws SQLException {
        String sql = """
                INSERT INTO reward_transactions (user_id, action_type, points_delta, reference_key, description)
                VALUES (?, ?, ?, ?, ?)
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, tx.getUserId());
            ps.setString(2, tx.getActionType().name());
            ps.setInt(3, tx.getPointsDelta());
            ps.setString(4, tx.getReferenceKey());
            ps.setString(5, tx.getDescription());
            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    tx.setTransactionId(keys.getLong(1));
                }
            }
            return tx;
        }
    }

    public List<RewardTransaction> findByUserId(Long userId) {
        String sql = """
                SELECT transaction_id, user_id, action_type, points_delta, reference_key, description, created_at
                FROM reward_transactions
                WHERE user_id = ?
                ORDER BY created_at DESC, transaction_id DESC
                """;
        List<RewardTransaction> list = new ArrayList<>();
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
            throw new DatabaseOperationException("Failed to load reward transaction history.", ex);
        }
    }

    private RewardTransaction mapRow(ResultSet rs) throws SQLException {
        RewardTransaction tx = new RewardTransaction();
        tx.setTransactionId(rs.getLong("transaction_id"));
        tx.setUserId(rs.getLong("user_id"));
        tx.setActionType(RewardActionType.valueOf(rs.getString("action_type")));
        tx.setPointsDelta(rs.getInt("points_delta"));
        tx.setReferenceKey(rs.getString("reference_key"));
        tx.setDescription(rs.getString("description"));
        Timestamp ts = rs.getTimestamp("created_at");
        if (ts != null) {
            tx.setCreatedAt(ts.toLocalDateTime());
        }
        return tx;
    }
}
