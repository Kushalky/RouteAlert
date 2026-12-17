package com.routealert.dao;

import com.routealert.enums.EventType;
import com.routealert.enums.ReportStatus;
import com.routealert.exceptions.DatabaseOperationException;
import com.routealert.interfaces.CrudRepository;
import com.routealert.model.Report;
import org.springframework.stereotype.Repository;

import java.sql.*;
import java.util.*;

/**
 * JDBC DAO for {@link Report} CRUD, user contribution history, and admin moderation queries.
 */
@Repository
public class ReportDAO implements CrudRepository<Report, Long> {

    private static final String BASE_REPORT_SELECT = """
            SELECT r.report_id, r.user_id, r.event_id, r.report_description, r.report_status,
                   r.admin_remarks, r.submitted_at, r.reviewed_at,
                   u.full_name AS reporter_name, u.email AS reporter_email,
                   e.title AS event_title, e.category AS event_category, e.location_name,
                   rc.road_name,
                   (SELECT COUNT(*) FROM confirmations c
                    WHERE c.event_id = r.event_id AND c.confirmation_status = 'CONFIRMED') AS confirmation_count,
                   (SELECT COUNT(*) FROM confirmations c
                    WHERE c.event_id = r.event_id AND c.confirmation_status = 'FLAGGED') AS flag_count
            FROM reports r
            JOIN users u ON r.user_id = u.user_id
            LEFT JOIN events e ON r.event_id = e.event_id
            LEFT JOIN road_closures rc ON rc.event_id = e.event_id
            """;

    private final DatabaseConnection db;

    public ReportDAO(DatabaseConnection db) {
        this.db = db;
    }

    @Override
    public Report save(Report report) {
        try (Connection conn = db.getConnection()) {
            return save(conn, report);
        } catch (SQLException ex) {
            throw new DatabaseOperationException("Failed to save report.", ex);
        }
    }

    public Report save(Connection conn, Report report) throws SQLException {
        String sql = """
                INSERT INTO reports (user_id, event_id, report_description, report_status, admin_remarks)
                VALUES (?, ?, ?, ?, ?)
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, report.getUserId());
            if (report.getEventId() != null) {
                ps.setLong(2, report.getEventId());
            } else {
                ps.setNull(2, Types.BIGINT);
            }
            ps.setString(3, report.getReportDescription());
            ps.setString(4, report.getReportStatus().name());
            ps.setString(5, report.getAdminRemarks());
            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    report.setReportId(keys.getLong(1));
                }
            }
            return report;
        }
    }

    @Override
    public Optional<Report> findById(Long reportId) {
        String sql = BASE_REPORT_SELECT + " WHERE r.report_id = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, reportId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        } catch (SQLException ex) {
            throw new DatabaseOperationException("Failed to find report.", ex);
        }
    }

    @Override
    public List<Report> findAll() {
        String sql = BASE_REPORT_SELECT + " ORDER BY r.submitted_at DESC";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            List<Report> list = new ArrayList<>();
            while (rs.next()) {
                list.add(mapRow(rs));
            }
            return list;
        } catch (SQLException ex) {
            throw new DatabaseOperationException("Failed to list reports.", ex);
        }
    }

    public List<Report> findByStatus(ReportStatus status) {
        String sql = BASE_REPORT_SELECT + " WHERE r.report_status = ? ORDER BY r.submitted_at DESC";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, status.name());
            try (ResultSet rs = ps.executeQuery()) {
                List<Report> list = new ArrayList<>();
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
                return list;
            }
        } catch (SQLException ex) {
            throw new DatabaseOperationException("Failed to filter reports by status.", ex);
        }
    }

    public List<Report> findByUserId(Long userId) {
        String sql = BASE_REPORT_SELECT + " WHERE r.user_id = ? ORDER BY r.submitted_at DESC";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                List<Report> list = new ArrayList<>();
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
                return list;
            }
        } catch (SQLException ex) {
            throw new DatabaseOperationException("Failed to retrieve user submissions.", ex);
        }
    }

    public List<Report> findFlaggedReports() {
        String sql = BASE_REPORT_SELECT + """
                WHERE EXISTS (
                    SELECT 1 FROM confirmations c
                    WHERE c.event_id = r.event_id AND c.confirmation_status = 'FLAGGED'
                )
                ORDER BY flag_count DESC, r.submitted_at DESC
                """;
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            List<Report> list = new ArrayList<>();
            while (rs.next()) {
                list.add(mapRow(rs));
            }
            return list;
        } catch (SQLException ex) {
            throw new DatabaseOperationException("Failed to load flagged reports.", ex);
        }
    }

    public Map<ReportStatus, Integer> getStatusCountsForUser(Long userId) {
        Map<ReportStatus, Integer> counts = new HashMap<>();
        for (ReportStatus status : ReportStatus.values()) {
            counts.put(status, 0);
        }
        String sql = "SELECT report_status, COUNT(*) AS cnt FROM reports WHERE user_id = ? GROUP BY report_status";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    ReportStatus st = ReportStatus.valueOf(rs.getString("report_status"));
                    counts.put(st, rs.getInt("cnt"));
                }
            }
            return counts;
        } catch (SQLException ex) {
            throw new DatabaseOperationException("Failed to count user reports by status.", ex);
        }
    }

    public int countByStatus(ReportStatus status) {
        String sql = "SELECT COUNT(*) FROM reports WHERE report_status = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, status.name());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        } catch (SQLException ex) {
            throw new DatabaseOperationException("Failed to count reports by status.", ex);
        }
    }

    @Override
    public boolean update(Report report) {
        String sql = "UPDATE reports SET report_description = ?, report_status = ?, admin_remarks = ?, reviewed_at = ? WHERE report_id = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, report.getReportDescription());
            ps.setString(2, report.getReportStatus().name());
            ps.setString(3, report.getAdminRemarks());
            ps.setTimestamp(4, report.getReviewedAt() != null ? Timestamp.valueOf(report.getReviewedAt()) : null);
            ps.setLong(5, report.getReportId());
            return ps.executeUpdate() > 0;
        } catch (SQLException ex) {
            throw new DatabaseOperationException("Failed to update report.", ex);
        }
    }

    public boolean updateModerationStatus(Connection conn, Long reportId, ReportStatus status, String remarks) throws SQLException {
        String sql = "UPDATE reports SET report_status = ?, admin_remarks = ?, reviewed_at = NOW() WHERE report_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, status.name());
            ps.setString(2, remarks);
            ps.setLong(3, reportId);
            return ps.executeUpdate() > 0;
        }
    }

    public boolean updateStatusByEventId(Connection conn, Long eventId, ReportStatus status, String remarks) throws SQLException {
        String sql = "UPDATE reports SET report_status = ?, admin_remarks = COALESCE(?, admin_remarks), reviewed_at = NOW() WHERE event_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, status.name());
            ps.setString(2, remarks);
            ps.setLong(3, eventId);
            return ps.executeUpdate() > 0;
        }
    }

    @Override
    public boolean deleteById(Long reportId) {
        String sql = "DELETE FROM reports WHERE report_id = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, reportId);
            return ps.executeUpdate() > 0;
        } catch (SQLException ex) {
            throw new DatabaseOperationException("Failed to delete report.", ex);
        }
    }

    private Report mapRow(ResultSet rs) throws SQLException {
        Report r = new Report();
        r.setReportId(rs.getLong("report_id"));
        r.setUserId(rs.getLong("user_id"));
        long eventId = rs.getLong("event_id");
        if (!rs.wasNull()) {
            r.setEventId(eventId);
        }
        r.setReportDescription(rs.getString("report_description"));
        r.setReportStatus(ReportStatus.valueOf(rs.getString("report_status")));
        r.setAdminRemarks(rs.getString("admin_remarks"));

        Timestamp submittedTs = rs.getTimestamp("submitted_at");
        if (submittedTs != null) r.setSubmittedAt(submittedTs.toLocalDateTime());
        Timestamp reviewedTs = rs.getTimestamp("reviewed_at");
        if (reviewedTs != null) r.setReviewedAt(reviewedTs.toLocalDateTime());

        r.setReporterName(rs.getString("reporter_name"));
        r.setReporterEmail(rs.getString("reporter_email"));
        r.setEventTitle(rs.getString("event_title"));
        String categoryStr = rs.getString("event_category");
        if (categoryStr != null) {
            r.setEventCategory(EventType.valueOf(categoryStr));
        }
        r.setLocationName(rs.getString("location_name"));
        r.setRoadName(rs.getString("road_name"));
        r.setConfirmationCount(rs.getInt("confirmation_count"));
        r.setFlagCount(rs.getInt("flag_count"));
        return r;
    }
}
