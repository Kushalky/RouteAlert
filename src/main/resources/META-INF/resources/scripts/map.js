/**
 * RouteAlert Google Maps-Inspired Leaflet Map Helper
 * Supports Road/Clean/Satellite base layers, animated active markers,
 * source-to-destination route polylines, marker focus, Google Maps handoff,
 * and interactive coordinate picking.
 */
window.RouteAlertMap = (function () {
    const instances = {};

    const TILE_LAYERS = {
        roadmap: {
            url: "https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png",
            attribution: '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors'
        },
        clean: {
            url: "https://{s}.basemaps.cartocdn.com/rastertiles/voyager/{z}/{x}/{y}{r}.png",
            attribution: '&copy; OpenStreetMap &copy; CARTO'
        },
        satellite: {
            url: "https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/{z}/{y}/{x}",
            attribution: 'Tiles &copy; Esri &mdash; Source: Esri, Maxar, Earthstar Geographics'
        }
    };

    function ensureLeafletReady(callback, attempt) {
        if (window.L && typeof window.L.map === "function") {
            callback();
            return;
        }
        if (attempt < 40) {
            setTimeout(function () {
                ensureLeafletReady(callback, attempt + 1);
            }, 100);
        } else {
            console.error("RouteAlertMap: Leaflet library failed to load.");
        }
    }

    function escapeHtml(value) {
        if (value === null || value === undefined) return "";
        return String(value)
            .replace(/&/g, "&amp;")
            .replace(/</g, "&lt;")
            .replace(/>/g, "&gt;")
            .replace(/"/g, "&quot;")
            .replace(/'/g, "&#39;");
    }

    function createColoredIcon(colorHex, isActive) {
        const safeColor = colorHex || "#2563eb";
        const pulseHtml = isActive
            ? '<span class="ra-leaflet-pin-pulse" style="background:' + safeColor + ';"></span>'
            : "";
        const svg =
            '<div style="position:relative;width:30px;height:40px;">' +
            pulseHtml +
            '<svg xmlns="http://www.w3.org/2000/svg" width="30" height="40" viewBox="0 0 30 40" style="position:relative;z-index:2;">' +
            '<path d="M15 0C6.716 0 0 6.716 0 15c0 10.5 15 25 15 25s15-14.5 15-25C30 6.716 23.284 0 15 0z" ' +
            'fill="' + safeColor + '" stroke="#ffffff" stroke-width="2.5"/>' +
            '<circle cx="15" cy="14.5" r="5.5" fill="#ffffff"/>' +
            "</svg></div>";
        return L.divIcon({
            className: "ra-leaflet-pin",
            html: svg,
            iconSize: [30, 40],
            iconAnchor: [15, 40],
            popupAnchor: [0, -36]
        });
    }

    function createEndpointIcon(letter, bgColor) {
        const html =
            '<div style="width:28px;height:28px;border-radius:50%;background:' + bgColor +
            ';color:#ffffff;font-weight:800;font-size:13px;display:flex;align-items:center;' +
            'justify-content:center;border:3px solid #ffffff;box-shadow:0 3px 10px rgba(0,0,0,0.35);">' +
            escapeHtml(letter) + "</div>";
        return L.divIcon({
            className: "ra-endpoint-pin",
            html: html,
            iconSize: [28, 28],
            iconAnchor: [14, 14],
            popupAnchor: [0, -14]
        });
    }

    function buildPopupHtml(containerId, ev) {
        const googleMapsUrl = "https://www.google.com/maps/search/?api=1&query="
            + encodeURIComponent(ev.latitude + "," + ev.longitude);
        const googleDirUrl = "https://www.google.com/maps/dir/?api=1&destination="
            + encodeURIComponent(ev.latitude + "," + ev.longitude);

        return '<div style="min-width:250px;font-family:Inter,Segoe UI,sans-serif;text-align:center;">' +
            '<div style="display:inline-block;padding:2px 9px;border-radius:999px;font-size:11px;font-weight:700;color:#fff;background:' +
            escapeHtml(ev.markerColor || "#2563eb") + ';margin-bottom:6px;">' +
            escapeHtml(ev.categoryLabel) + "</div>" +
            '<div style="font-weight:700;font-size:14px;color:#0f172a;margin-bottom:5px;">' +
            escapeHtml(ev.title) + "</div>" +
            '<div style="font-size:12px;color:#475569;margin-bottom:3px;"><strong>Location:</strong> ' +
            escapeHtml(ev.locationName) + "</div>" +
            '<div style="font-size:12px;color:#475569;margin-bottom:3px;"><strong>Affected Road:</strong> ' +
            escapeHtml(ev.roadName || "N/A") + "</div>" +
            '<div style="font-size:11px;color:#64748b;margin-bottom:9px;"><strong>Updated:</strong> ' +
            escapeHtml(ev.updatedAt) + " &bull; <strong>Status:</strong> " + escapeHtml(ev.lifecycleLabel) + "</div>" +
            '<div style="display:flex;flex-direction:column;gap:6px;">' +
            '<button type="button" onclick="window.RouteAlertMap.openDetails(\'' + escapeHtml(containerId) + '\',' + Number(ev.eventId) + ')" ' +
            'style="width:100%;padding:7px 10px;border:none;border-radius:8px;background:#2563eb;color:#fff;font-weight:600;font-size:12px;cursor:pointer;">' +
            "Open Event Details &rarr;</button>" +
            '<div style="display:flex;gap:6px;">' +
            '<a href="' + googleMapsUrl + '" target="_blank" rel="noopener" ' +
            'style="flex:1;padding:6px 8px;border:1px solid #dadce0;border-radius:8px;background:#fff;color:#1a73e8;font-weight:600;font-size:11px;text-decoration:none;">' +
            "Google Maps</a>" +
            '<a href="' + googleDirUrl + '" target="_blank" rel="noopener" ' +
            'style="flex:1;padding:6px 8px;border:1px solid #dadce0;border-radius:8px;background:#fff;color:#ea580c;font-weight:600;font-size:11px;text-decoration:none;">' +
            "Directions</a>" +
            "</div></div></div>";
    }

    function init(containerId, centerLat, centerLng, zoom, pickerMode) {
        ensureLeafletReady(function () {
            const container = document.getElementById(containerId);
            if (!container) return;

            if (instances[containerId]) {
                instances[containerId].map.remove();
                delete instances[containerId];
            }

            const map = L.map(containerId, {
                zoomControl: false,
                scrollWheelZoom: true
            }).setView([centerLat, centerLng], zoom || 12);

            L.control.zoom({ position: "bottomright" }).addTo(map);

            const defaultSpec = TILE_LAYERS.roadmap;
            const baseLayer = L.tileLayer(defaultSpec.url, {
                maxZoom: 19,
                attribution: defaultSpec.attribution
            }).addTo(map);

            const routeLayer = L.layerGroup().addTo(map);
            const markerLayer = L.layerGroup().addTo(map);
            let pickerMarker = null;

            if (pickerMode) {
                map.on("click", function (e) {
                    const lat = Number(e.latlng.lat.toFixed(6));
                    const lng = Number(e.latlng.lng.toFixed(6));
                    if (pickerMarker) {
                        pickerMarker.setLatLng([lat, lng]);
                    } else {
                        pickerMarker = L.marker([lat, lng], {
                            icon: createColoredIcon("#f97316", true)
                        }).addTo(map);
                    }
                    pickerMarker.bindPopup("Selected location: " + lat + ", " + lng).openPopup();
                    if (container.$server && typeof container.$server.onCoordinatePicked === "function") {
                        container.$server.onCoordinatePicked(lat, lng);
                    }
                });
            }

            instances[containerId] = {
                map: map,
                baseLayer: baseLayer,
                routeLayer: routeLayer,
                markerLayer: markerLayer,
                markersByEventId: {},
                container: container,
                pickerMarker: pickerMarker
            };

            setTimeout(function () {
                map.invalidateSize();
            }, 250);
        }, 0);
    }

    function setMapStyle(containerId, styleKey) {
        ensureLeafletReady(function () {
            const inst = instances[containerId];
            if (!inst) return;
            const spec = TILE_LAYERS[styleKey] || TILE_LAYERS.clean;
            inst.map.removeLayer(inst.baseLayer);
            inst.baseLayer = L.tileLayer(spec.url, {
                maxZoom: 19,
                attribution: spec.attribution
            }).addTo(inst.map);
            inst.baseLayer.bringToBack();
        }, 0);
    }

    function locateUser(containerId) {
        ensureLeafletReady(function () {
            const inst = instances[containerId];
            if (!inst || !navigator.geolocation) return;
            navigator.geolocation.getCurrentPosition(function (pos) {
                const lat = pos.coords.latitude;
                const lng = pos.coords.longitude;
                inst.map.flyTo([lat, lng], 14, { duration: 1.0 });
                L.circleMarker([lat, lng], {
                    radius: 8,
                    fillColor: "#1a73e8",
                    color: "#ffffff",
                    weight: 3,
                    opacity: 1,
                    fillOpacity: 1
                }).addTo(inst.map).bindPopup("Your current location").openPopup();
            });
        }, 0);
    }

    function setMarkers(containerId, eventsJson, fitBounds, focusEventId) {
        ensureLeafletReady(function () {
            const inst = instances[containerId];
            if (!inst) return;

            inst.markerLayer.clearLayers();
            inst.markersByEventId = {};
            let events = [];
            try {
                events = typeof eventsJson === "string" ? JSON.parse(eventsJson) : (eventsJson || []);
            } catch (err) {
                console.error("Failed to parse RouteAlert marker data", err);
                return;
            }

            const bounds = [];
            let focusMarker = null;
            events.forEach(function (ev) {
                if (typeof ev.latitude !== "number" || typeof ev.longitude !== "number") return;

                const isActive = ev.lifecycleLabel === "Active Now";
                const marker = L.marker([ev.latitude, ev.longitude], {
                    icon: createColoredIcon(ev.markerColor, isActive)
                });

                marker.bindPopup(buildPopupHtml(containerId, ev));
                marker.addTo(inst.markerLayer);
                inst.markersByEventId[ev.eventId] = marker;
                bounds.push([ev.latitude, ev.longitude]);

                if (focusEventId && Number(ev.eventId) === Number(focusEventId)) {
                    focusMarker = marker;
                }
            });

            if (focusMarker) {
                const pos = focusMarker.getLatLng();
                inst.map.setView(pos, 15);
                focusMarker.openPopup();
            } else if (fitBounds && bounds.length > 0) {
                if (bounds.length === 1) {
                    inst.map.flyTo(bounds[0], 15, { duration: 0.8 });
                } else {
                    inst.map.fitBounds(bounds, { padding: [45, 45], maxZoom: 15 });
                }
            }
            inst.map.invalidateSize();
        }, 0);
    }

    function drawRoute(containerId, routeJson) {
        ensureLeafletReady(function () {
            const inst = instances[containerId];
            if (!inst) return;

            inst.routeLayer.clearLayers();
            inst.markerLayer.clearLayers();

            let data;
            try {
                data = typeof routeJson === "string" ? JSON.parse(routeJson) : routeJson;
            } catch (err) {
                console.error("Failed to parse route JSON", err);
                return;
            }
            if (!data || !Array.isArray(data.points) || data.points.length < 2) {
                return;
            }

            const latLngs = data.points.map(function (p) {
                return [p.lat, p.lng];
            });

            // White outer casing + Google-blue route polyline
            L.polyline(latLngs, {
                color: "#ffffff",
                weight: 9,
                opacity: 0.9
            }).addTo(inst.routeLayer);

            const lineColor = (data.disruptions && data.disruptions.length > 0) ? "#ea580c" : "#1a73e8";
            const routeLine = L.polyline(latLngs, {
                color: lineColor,
                weight: 5.5,
                opacity: 0.92
            }).addTo(inst.routeLayer);

            let combinedBounds = routeLine.getBounds();

            // Render calculated alternative route (emerald green) if provided
            if (Array.isArray(data.alternativePoints) && data.alternativePoints.length >= 2) {
                const altLatLngs = data.alternativePoints.map(function (p) {
                    return [p.lat, p.lng];
                });
                L.polyline(altLatLngs, {
                    color: "#ffffff",
                    weight: 8,
                    opacity: 0.85
                }).addTo(inst.routeLayer);

                const altLine = L.polyline(altLatLngs, {
                    color: "#10b981",
                    weight: 5,
                    opacity: 0.95,
                    dashArray: "10, 6"
                }).addTo(inst.routeLayer);
                altLine.bindPopup("<strong>Alternative Route</strong><br>" + escapeHtml(data.alternativeSummary || "Calculated bypass route"));
                combinedBounds = combinedBounds.extend(altLine.getBounds());
            }

            // Start & Destination pins
            const startPt = latLngs[0];
            const endPt = latLngs[latLngs.length - 1];
            L.marker(startPt, { icon: createEndpointIcon("A", "#16a34a") })
                .bindPopup("<strong>Source:</strong> " + escapeHtml(data.sourceLabel || "Start"))
                .addTo(inst.routeLayer);

            L.marker(endPt, { icon: createEndpointIcon("B", "#0f172a") })
                .bindPopup("<strong>Destination:</strong> " + escapeHtml(data.destinationLabel || "Destination"))
                .addTo(inst.routeLayer);

            // Matched disruption markers along the route
            if (Array.isArray(data.disruptions)) {
                data.disruptions.forEach(function (ev) {
                    if (typeof ev.latitude !== "number" || typeof ev.longitude !== "number") return;
                    const marker = L.marker([ev.latitude, ev.longitude], {
                        icon: createColoredIcon(ev.markerColor || "#dc2626", true)
                    });
                    marker.bindPopup(buildPopupHtml(containerId, ev));
                    marker.addTo(inst.markerLayer);
                });
            }

            inst.map.fitBounds(combinedBounds, { padding: [45, 45], maxZoom: 15 });
            inst.map.invalidateSize();
        }, 0);
    }

    function clearRoute(containerId) {
        ensureLeafletReady(function () {
            const inst = instances[containerId];
            if (!inst) return;
            inst.routeLayer.clearLayers();
        }, 0);
    }

    function focusLocation(containerId, lat, lng, zoom) {
        ensureLeafletReady(function () {
            const inst = instances[containerId];
            if (!inst) return;
            inst.map.flyTo([lat, lng], zoom || 15, { duration: 0.9 });
            inst.map.invalidateSize();
        }, 0);
    }

    function openDetails(containerId, eventId) {
        const inst = instances[containerId];
        if (inst && inst.container.$server && typeof inst.container.$server.openEventDetails === "function") {
            inst.container.$server.openEventDetails(eventId);
        } else {
            window.location.href = "/event/" + eventId;
        }
    }

    return {
        init: init,
        setMarkers: setMarkers,
        drawRoute: drawRoute,
        clearRoute: clearRoute,
        focusLocation: focusLocation,
        setMapStyle: setMapStyle,
        locateUser: locateUser,
        openDetails: openDetails
    };
})();
