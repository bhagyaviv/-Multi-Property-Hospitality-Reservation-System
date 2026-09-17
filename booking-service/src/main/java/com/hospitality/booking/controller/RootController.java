package com.hospitality.booking.controller;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

@RestController
public class RootController {

    @GetMapping(value = {"/", "/actuator/info", "/actuator/health"}, produces = MediaType.TEXT_HTML_VALUE)
    public String statusHtml() {
        return """
            <!DOCTYPE html>
            <html lang="en">
            <head>
                <meta charset="UTF-8">
                <meta name="viewport" content="width=device-width, initial-scale=1.0">
                <title>Booking Service (:8084) - GrandStay</title>
                <link href="https://fonts.googleapis.com/css2?family=Plus+Jakarta+Sans:wght@400;600;700;800&display=swap" rel="stylesheet">
                <style>
                    :root { --primary: #2563eb; --primary-hover: #1d4ed8; --bg: #0f172a; --card: #1e293b; --border: #334155; --text: #f8fafc; --text-muted: #94a3b8; --success: #10b981; }
                    * { box-sizing: border-box; margin: 0; padding: 0; }
                    body { font-family: 'Plus Jakarta Sans', -apple-system, sans-serif; background: var(--bg); color: var(--text); min-height: 100vh; display: flex; align-items: center; justify-content: center; padding: 2rem; }
                    .container { background: var(--card); border: 1px solid var(--border); border-radius: 16px; max-width: 640px; width: 100%; padding: 2.2rem; box-shadow: 0 25px 50px -12px rgba(0,0,0,0.5); }
                    .header { display: flex; align-items: center; justify-content: space-between; border-bottom: 1px solid var(--border); padding-bottom: 1.25rem; margin-bottom: 1.25rem; }
                    .brand { font-size: 1.35rem; font-weight: 800; color: #60a5fa; }
                    .status-pill { background: rgba(16, 185, 129, 0.2); color: var(--success); border: 1px solid rgba(16, 185, 129, 0.4); padding: 0.35rem 0.85rem; border-radius: 9999px; font-size: 0.8rem; font-weight: 700; display: flex; align-items: center; gap: 0.4rem; }
                    .pulse { width: 8px; height: 8px; background: var(--success); border-radius: 50%; display: inline-block; box-shadow: 0 0 8px var(--success); }
                    .meta-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 0.75rem; margin-bottom: 1.5rem; }
                    .meta-card { background: rgba(15, 23, 42, 0.6); border: 1px solid var(--border); padding: 0.75rem 1rem; border-radius: 8px; font-size: 0.88rem; }
                    .meta-label { color: var(--text-muted); font-size: 0.78rem; text-transform: uppercase; letter-spacing: 0.05em; font-weight: 600; margin-bottom: 0.25rem; }
                    .meta-val { font-weight: 700; color: #f8fafc; }
                    .endpoints-title { font-size: 0.85rem; text-transform: uppercase; color: var(--text-muted); letter-spacing: 0.05em; font-weight: 700; margin-bottom: 0.75rem; }
                    .endpoint-item { display: flex; align-items: center; justify-content: space-between; background: rgba(15, 23, 42, 0.6); border: 1px solid var(--border); padding: 0.55rem 0.9rem; border-radius: 8px; margin-bottom: 0.5rem; font-size: 0.85rem; }
                    .badge-method { background: #3b82f6; color: white; padding: 0.2rem 0.5rem; border-radius: 4px; font-weight: 700; font-size: 0.72rem; }
                    .badge-post { background: #10b981; }
                    .badge-put { background: #f59e0b; }
                    .endpoint-path { font-family: monospace; color: #93c5fd; font-weight: 600; }
                    .btn-group { display: grid; grid-template-columns: 1fr 1fr; gap: 0.75rem; margin-top: 1.5rem; }
                    .btn { display: flex; align-items: center; justify-content: center; gap: 0.5rem; padding: 0.75rem 1rem; border-radius: 8px; font-weight: 700; font-size: 0.88rem; text-decoration: none; transition: all 0.2s ease; text-align: center; }
                    .btn-primary { background: var(--primary); color: white; }
                    .btn-primary:hover { background: var(--primary-hover); transform: translateY(-2px); }
                    .btn-secondary { background: #334155; color: #f8fafc; }
                    .btn-secondary:hover { background: #475569; transform: translateY(-2px); }
                </style>
            </head>
            <body>
                <div class="container">
                    <div class="header">
                        <div class="brand">📅 booking-service</div>
                        <div class="status-pill"><span class="pulse"></span> UP (:8084)</div>
                    </div>
                    <div class="meta-grid">
                        <div class="meta-card"><div class="meta-label">Port</div><div class="meta-val">8084</div></div>
                        <div class="meta-card"><div class="meta-label">Database</div><div class="meta-val">hospitality_booking_db</div></div>
                        <div class="meta-card"><div class="meta-label">Concurrency</div><div class="meta-val">Pessimistic Lock (409 Conflict)</div></div>
                        <div class="meta-card"><div class="meta-label">Integration</div><div class="meta-val">Feign & RestTemplate</div></div>
                    </div>
                    <div class="endpoints-title">Exposed Microservice Endpoints</div>
                    <div class="endpoint-item"><span class="badge-method badge-post">POST</span> <span class="endpoint-path">/api/bookings</span> <span>Create reservation (No double-booking)</span></div>
                    <div class="endpoint-item"><span class="badge-method">GET</span> <span class="endpoint-path">/api/bookings/my</span> <span>User booking history</span></div>
                    <div class="endpoint-item"><span class="badge-method badge-put">PUT</span> <span class="endpoint-path">/api/bookings/{id}/cancel</span> <span>Cancel reservation</span></div>
                    <div class="btn-group">
                        <a href="http://localhost:5173" class="btn btn-primary" target="_blank">🚀 Launch Frontend (:5173)</a>
                        <a href="http://localhost:8761" class="btn btn-secondary" target="_blank">🔍 Eureka Dashboard (:8761)</a>
                    </div>
                </div>
            </body>
            </html>
            """;
    }

    @GetMapping(value = {"/", "/actuator/info", "/actuator/health", "/api/status"}, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> statusJson() {
        Map<String, Object> status = new HashMap<>();
        status.put("service", "booking-service");
        status.put("status", "UP");
        status.put("port", 8084);
        status.put("database", "hospitality_booking_db");
        status.put("timestamp", LocalDateTime.now().toString());
        return ResponseEntity.ok(status);
    }
}
