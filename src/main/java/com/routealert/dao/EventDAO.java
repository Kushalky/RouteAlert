package com.routealert.dao;

import com.routealert.enums.DisruptionLevel;
import com.routealert.enums.EventType;
import com.routealert.enums.ReportStatus;
import com.routealert.exceptions.DatabaseOperationException;
import com.routealert.interfaces.CrudRepository;
import com.routealert.model.Event;
import com.routealert.model.RoadClosure;
import org.springframework.stereotype.Repository;

import java.sql.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * JDBC DAO for {@link Event} queries, filtering, lifecycle expiration updates, and transactional writes.
 */
@Repository
public class EventDAO implements CrudRepository<Event, Long> {

    private static final String BASE_EVENT_SELECT = """
            SELECT e.event_id, e.title, e.category, e.description, e.location_name,
                   e.latitude, e.longitude, e.start_time, e.end_time, e.status,
                   e.created_at, e.updated_at,
                   rc.closure_id, rc.road_name, rc.disruption_level, rc.alternative_route, rc.route_description,
                   (SELECT u.full_name FROM reports r JOIN users u ON r.user_id = u.user_id
                    WHERE r.event_id = e.event_id ORDER BY r.submitted_at ASC LIMIT 1) AS reported_by_name,
                   (SELECT COUNT(*) FROM confirmations c
                    WHERE c.event_id = e.event_id AND c.confirmation_status = 'CONFIRMED') AS confirmation_count,
                   (SELECT COUNT(*) FROM confirmations c
                    WHERE c.event_id = e.event_id AND c.confirmation_status = 'FLAGGED') AS flag_count,
                   (SELECT ei.image_path FROM event_images ei
                    WHERE ei.event_id = e.event_id ORDER BY ei.uploaded_at DESC LIMIT 1) AS primary_image_path
            FROM events e
            LEFT JOIN road_closures rc ON rc.event_id = e.event_id
            """;

    private final DatabaseConnection db;

    public EventDAO(DatabaseConnection db) {
        this.db = db;
    }

    @Override
    public Event save(Event event) {
        try (Connection conn = db.getConnection()) {
            return save(conn, event);
        } catch (SQLException ex) {
            throw new DatabaseOperationException("Failed to save event.", ex);
        }
    }

    public Event save(Connection conn, Event event) throws SQLException {
        String sql = """
                INSERT INTO events (title, category, description, location_name, latitude, longitude, start_time, end_time, status)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, event.getTitle());
            ps.setString(2, event.getCategory().name());
            ps.setString(3, event.getDescription());
            ps.setString(4, event.getLocationName());
            ps.setDouble(5, event.getLatitude());
            ps.setDouble(6, event.getLongitude());
            ps.setTimestamp(7, Timestamp.valueOf(event.getStartTime()));
            ps.setTimestamp(8, Timestamp.valueOf(event.getEndTime()));
            ps.setString(9, event.getStatus().name());
            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    event.setEventId(keys.getLong(1));
                }
            }
            return event;
        }
    }

    @Override
    public Optional<Event> findById(Long eventId) {
        String sql = BASE_EVENT_SELECT + " WHERE e.event_id = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, eventId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRichRow(rs));
                }
                return Optional.empty();
            }
        } catch (SQLException ex) {
            throw new DatabaseOperationException("Failed to retrieve event details.", ex);
        }
    }

    @Override
    public List<Event> findAll() {
        String sql = BASE_EVENT_SELECT + " ORDER BY e.created_at DESC";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            List<Event> events = new ArrayList<>();
            while (rs.next()) {
                events.add(mapRichRow(rs));
            }
            return events;
        } catch (SQLException ex) {
            throw new DatabaseOperationException("Failed to load events.", ex);
        }
    }

    public List<Event> findPublicEvents(String searchQuery, EventType category, String lifecycleFilter,
                                        LocalDate onDate, boolean sortUpcomingFirst) {
        return findPublicEvents(searchQuery, category, null, lifecycleFilter, onDate, sortUpcomingFirst);
    }

    public List<Event> findPublicEvents(String searchQuery, EventType category, String locationFilter,
                                        String lifecycleFilter, LocalDate onDate, boolean sortUpcomingFirst) {
        StringBuilder sql = new StringBuilder(BASE_EVENT_SELECT);
        List<Object> params = new ArrayList<>();

        // Only APPROVED or RESOLVED events appear publicly; never PENDING, REJECTED, or EXPIRED
        if ("RESOLVED".equalsIgnoreCase(lifecycleFilter)) {
            sql.append(" WHERE e.status = 'RESOLVED'");
        } else if ("ACTIVE".equalsIgnoreCase(lifecycleFilter)) {
            sql.append(" WHERE e.status = 'APPROVED' AND e.start_time <= NOW() AND e.end_time >= NOW()");
        } else if ("UPCOMING".equalsIgnoreCase(lifecycleFilter)) {
            sql.append(" WHERE e.status = 'APPROVED' AND e.start_time > NOW()");
        } else {
            sql.append(" WHERE e.status IN ('APPROVED', 'RESOLVED')");
        }

        if (category != null) {
            sql.append(" AND e.category = ?");
            params.add(category.name());
        }

        if (locationFilter != null && !locationFilter.isBlank()) {
            sql.append(" AND e.location_name LIKE ?");
            params.add("%" + locationFilter.trim() + "%");
        }

        if (searchQuery != null && !searchQuery.isBlank()) {
            String like = "%" + searchQuery.trim() + "%";
            sql.append(" AND (e.title LIKE ? OR e.location_name LIKE ? OR e.description LIKE ? OR rc.road_name LIKE ?)");
            params.add(like);
            params.add(like);
            params.add(like);
            params.add(like);
        }

        if (onDate != null) {
            sql.append(" AND DATE(e.start_time) <= ? AND DATE(e.end_time) >= ?");
            params.add(Date.valueOf(onDate));
            params.add(Date.valueOf(onDate));
        }

        if (sortUpcomingFirst) {
            sql.append(" ORDER BY e.start_time ASC");
        } else {
            sql.append(" ORDER BY e.updated_at DESC, e.created_at DESC");
        }

        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }
            try (ResultSet rs = ps.executeQuery()) {
                List<Event> list = new ArrayList<>();
                while (rs.next()) {
                    list.add(mapRichRow(rs));
                }
                return list;
            }
        } catch (SQLException ex) {
            throw new DatabaseOperationException("Failed to search public events.", ex);
        }
    }

    public List<Event> findRecentApprovedEvents(int limit) {
        String sql = BASE_EVENT_SELECT + " WHERE e.status = 'APPROVED' ORDER BY e.updated_at DESC LIMIT ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, limit);
            try (ResultSet rs = ps.executeQuery()) {
                List<Event> list = new ArrayList<>();
                while (rs.next()) {
                    list.add(mapRichRow(rs));
                }
                return list;
            }
        } catch (SQLException ex) {
            throw new DatabaseOperationException("Failed to load recent approved events.", ex);
        }
    }

    public List<Event> findCandidateDuplicates(EventType category, LocalDateTime windowStart, LocalDateTime windowEnd) {
        String sql = BASE_EVENT_SELECT + """
                WHERE e.status IN ('PENDING', 'APPROVED')
                  AND e.category = ?
                  AND e.start_time <= ?
                  AND e.end_time >= ?
                """;
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, category.name());
            ps.setTimestamp(2, Timestamp.valueOf(windowEnd));
            ps.setTimestamp(3, Timestamp.valueOf(windowStart));
            try (ResultSet rs = ps.executeQuery()) {
                List<Event> list = new ArrayList<>();
                while (rs.next()) {
                    list.add(mapRichRow(rs));
                }
                return list;
            }
        } catch (SQLException ex) {
            throw new DatabaseOperationException("Failed to check candidate duplicate events.", ex);
        }
    }

    @Override
    public boolean update(Event event) {
        try (Connection conn = db.getConnection()) {
            return update(conn, event);
        } catch (SQLException ex) {
            throw new DatabaseOperationException("Failed to update event.", ex);
        }
    }

    public boolean update(Connection conn, Event event) throws SQLException {
        String sql = """
                UPDATE events
                SET title = ?, category = ?, description = ?, location_name = ?,
                    latitude = ?, longitude = ?, start_time = ?, end_time = ?, status = ?
                WHERE event_id = ?
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, event.getTitle());
            ps.setString(2, event.getCategory().name());
            ps.setString(3, event.getDescription());
            ps.setString(4, event.getLocationName());
            ps.setDouble(5, event.getLatitude());
            ps.setDouble(6, event.getLongitude());
            ps.setTimestamp(7, Timestamp.valueOf(event.getStartTime()));
            ps.setTimestamp(8, Timestamp.valueOf(event.getEndTime()));
            ps.setString(9, event.getStatus().name());
            ps.setLong(10, event.getEventId());
            return ps.executeUpdate() > 0;
        }
    }

    public boolean updateStatus(Connection conn, Long eventId, ReportStatus status) throws SQLException {
        String sql = "UPDATE events SET status = ? WHERE event_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, status.name());
            ps.setLong(2, eventId);
            return ps.executeUpdate() > 0;
        }
    }

    public int markExpiredEvents() {
        String updateEventsSql = "UPDATE events SET status = 'EXPIRED' WHERE status = 'APPROVED' AND end_time < NOW()";
        String updateReportsSql = """
                UPDATE reports r
                JOIN events e ON r.event_id = e.event_id
                SET r.report_status = 'EXPIRED'
                WHERE e.status = 'EXPIRED' AND r.report_status = 'APPROVED'
                """;
        Connection conn = null;
        try {
            conn = db.getConnection();
            conn.setAutoCommit(false);
            int expiredCount;
            try (PreparedStatement ps1 = conn.prepareStatement(updateEventsSql)) {
                expiredCount = ps1.executeUpdate();
            }
            if (expiredCount > 0) {
                try (PreparedStatement ps2 = conn.prepareStatement(updateReportsSql)) {
                    ps2.executeUpdate();
                }
            }
            conn.commit();
            return expiredCount;
        } catch (SQLException ex) {
            db.rollbackQuietly(conn);
            throw new DatabaseOperationException("Failed to expire outdated events.", ex);
        } finally {
            db.closeQuietly(conn);
        }
    }

    @Override
    public boolean deleteById(Long eventId) {
        String sql = "DELETE FROM events WHERE event_id = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, eventId);
            return ps.executeUpdate() > 0;
        } catch (SQLException ex) {
            throw new DatabaseOperationException("Failed to delete event.", ex);
        }
    }

    public int countTotalEvents() {
        return runScalarCount("SELECT COUNT(*) FROM events");
    }

    public int countActiveApprovedClosures() {
        return runScalarCount("SELECT COUNT(*) FROM events WHERE status = 'APPROVED' AND end_time >= NOW()");
    }

    /**
     * Returns all APPROVED events that are currently active or upcoming (excluding RESOLVED, EXPIRED, PENDING, REJECTED)
     * for geographic route-overlap evaluation.
     */
    public List<Event> findActiveAndUpcomingApprovedEvents() {
        String sql = BASE_EVENT_SELECT + " WHERE e.status = 'APPROVED' AND e.end_time >= NOW() ORDER BY e.start_time ASC";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            List<Event> list = new ArrayList<>();
            while (rs.next()) {
                list.add(mapRichRow(rs));
            }
            return list;
        } catch (SQLException ex) {
            throw new DatabaseOperationException("Failed to load approved active disruptions.", ex);
        }
    }

    /**
     * Returns distinct public location names for location dropdown filtering and quick selection.
     */
    public List<String> findDistinctPublicLocations() {
        String sql = "SELECT DISTINCT location_name FROM events WHERE status IN ('APPROVED', 'RESOLVED') ORDER BY location_name ASC";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            List<String> locations = new ArrayList<>();
            while (rs.next()) {
                locations.add(rs.getString("location_name"));
            }
            return locations;
        } catch (SQLException ex) {
            throw new DatabaseOperationException("Failed to load public locations.", ex);
        }
    }

    /**
     * Matches an entered location text against stored public event locations or road names as a local geocoding fallback.
     */
    public Optional<Event> findFirstMatchingPublicLocation(String locationQuery) {
        if (locationQuery == null || locationQuery.isBlank()) {
            return Optional.empty();
        }
        String sql = BASE_EVENT_SELECT + """
                WHERE e.status IN ('APPROVED', 'RESOLVED')
                  AND (LOWER(e.location_name) LIKE LOWER(?) OR LOWER(rc.road_name) LIKE LOWER(?))
                ORDER BY e.updated_at DESC
                LIMIT 1
                """;
        String like = "%" + locationQuery.trim() + "%";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, like);
            ps.setString(2, like);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRichRow(rs)) : Optional.empty();
            }
        } catch (SQLException ex) {
            throw new DatabaseOperationException("Failed to look up local location coordinates.", ex);
        }
    }

    private int runScalarCount(String sql) {
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        } catch (SQLException ex) {
            throw new DatabaseOperationException("Failed to compute event statistics.", ex);
        }
    }

    private Event mapRichRow(ResultSet rs) throws SQLException {
        Event e = new Event();
        e.setEventId(rs.getLong("event_id"));
        e.setTitle(rs.getString("title"));
        e.setCategory(EventType.valueOf(rs.getString("category")));
        e.setDescription(rs.getString("description"));
        e.setLocationName(rs.getString("location_name"));
        e.setLatitude(rs.getDouble("latitude"));
        e.setLongitude(rs.getDouble("longitude"));
        e.setStartTime(rs.getTimestamp("start_time").toLocalDateTime());
        e.setEndTime(rs.getTimestamp("end_time").toLocalDateTime());
        e.setStatus(ReportStatus.valueOf(rs.getString("status")));

        Timestamp createdTs = rs.getTimestamp("created_at");
        if (createdTs != null) e.setCreatedAt(createdTs.toLocalDateTime());
        Timestamp updatedTs = rs.getTimestamp("updated_at");
        if (updatedTs != null) e.setUpdatedAt(updatedTs.toLocalDateTime());

        long closureId = rs.getLong("closure_id");
        if (!rs.wasNull()) {
            RoadClosure rc = new RoadClosure();
            rc.setClosureId(closureId);
            rc.setEventId(e.getEventId());
            rc.setRoadName(rs.getString("road_name"));
            rc.setDisruptionLevel(DisruptionLevel.valueOf(rs.getString("disruption_level")));
            rc.setAlternativeRoute(rs.getString("alternative_route"));
            rc.setRouteDescription(rs.getString("route_description"));
            e.setRoadClosure(rc);
        }

        e.setReportedByName(rs.getString("reported_by_name"));
        e.setConfirmationCount(rs.getInt("confirmation_count"));
        e.setFlagCount(rs.getInt("flag_count"));
        e.setPrimaryImagePath(rs.getString("primary_image_path"));
        return e;
    }
}
