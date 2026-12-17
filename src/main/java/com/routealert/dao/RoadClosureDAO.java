package com.routealert.dao;

import com.routealert.enums.DisruptionLevel;
import com.routealert.exceptions.DatabaseOperationException;
import com.routealert.interfaces.CrudRepository;
import com.routealert.model.RoadClosure;
import org.springframework.stereotype.Repository;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * JDBC DAO for {@link RoadClosure} persistence including alternative route guidance.
 */
@Repository
public class RoadClosureDAO implements CrudRepository<RoadClosure, Long> {

    private final DatabaseConnection db;

    public RoadClosureDAO(DatabaseConnection db) {
        this.db = db;
    }

    @Override
    public RoadClosure save(RoadClosure closure) {
        try (Connection conn = db.getConnection()) {
            return save(conn, closure);
        } catch (SQLException ex) {
            throw new DatabaseOperationException("Failed to save road closure.", ex);
        }
    }

    public RoadClosure save(Connection conn, RoadClosure closure) throws SQLException {
        String sql = """
                INSERT INTO road_closures (event_id, road_name, disruption_level, alternative_route, route_description)
                VALUES (?, ?, ?, ?, ?)
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, closure.getEventId());
            ps.setString(2, closure.getRoadName());
            ps.setString(3, closure.getDisruptionLevel().name());
            ps.setString(4, closure.getAlternativeRoute());
            ps.setString(5, closure.getRouteDescription());
            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    closure.setClosureId(keys.getLong(1));
                }
            }
            return closure;
        }
    }

    @Override
    public Optional<RoadClosure> findById(Long closureId) {
        String sql = "SELECT closure_id, event_id, road_name, disruption_level, alternative_route, route_description FROM road_closures WHERE closure_id = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, closureId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        } catch (SQLException ex) {
            throw new DatabaseOperationException("Failed to find road closure.", ex);
        }
    }

    public Optional<RoadClosure> findByEventId(Long eventId) {
        String sql = "SELECT closure_id, event_id, road_name, disruption_level, alternative_route, route_description FROM road_closures WHERE event_id = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, eventId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        } catch (SQLException ex) {
            throw new DatabaseOperationException("Failed to find road closure by event ID.", ex);
        }
    }

    @Override
    public List<RoadClosure> findAll() {
        String sql = "SELECT closure_id, event_id, road_name, disruption_level, alternative_route, route_description FROM road_closures";
        List<RoadClosure> list = new ArrayList<>();
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapRow(rs));
            }
            return list;
        } catch (SQLException ex) {
            throw new DatabaseOperationException("Failed to list road closures.", ex);
        }
    }

    @Override
    public boolean update(RoadClosure closure) {
        try (Connection conn = db.getConnection()) {
            return update(conn, closure);
        } catch (SQLException ex) {
            throw new DatabaseOperationException("Failed to update road closure.", ex);
        }
    }

    public boolean update(Connection conn, RoadClosure closure) throws SQLException {
        String sql = """
                UPDATE road_closures
                SET road_name = ?, disruption_level = ?, alternative_route = ?, route_description = ?
                WHERE event_id = ?
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, closure.getRoadName());
            ps.setString(2, closure.getDisruptionLevel().name());
            ps.setString(3, closure.getAlternativeRoute());
            ps.setString(4, closure.getRouteDescription());
            ps.setLong(5, closure.getEventId());
            return ps.executeUpdate() > 0;
        }
    }

    @Override
    public boolean deleteById(Long closureId) {
        String sql = "DELETE FROM road_closures WHERE closure_id = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, closureId);
            return ps.executeUpdate() > 0;
        } catch (SQLException ex) {
            throw new DatabaseOperationException("Failed to delete road closure.", ex);
        }
    }

    private RoadClosure mapRow(ResultSet rs) throws SQLException {
        RoadClosure rc = new RoadClosure();
        rc.setClosureId(rs.getLong("closure_id"));
        rc.setEventId(rs.getLong("event_id"));
        rc.setRoadName(rs.getString("road_name"));
        rc.setDisruptionLevel(DisruptionLevel.valueOf(rs.getString("disruption_level")));
        rc.setAlternativeRoute(rs.getString("alternative_route"));
        rc.setRouteDescription(rs.getString("route_description"));
        return rc;
    }
}
