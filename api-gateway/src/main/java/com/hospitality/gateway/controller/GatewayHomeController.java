package com.hospitality.gateway.controller;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

@RestController
public class GatewayHomeController {

    @GetMapping(value = {"/", "/actuator/info", "/actuator/health"}, produces = MediaType.TEXT_HTML_VALUE)
    public Mono<String> home() {
        String html = """
            <!DOCTYPE html>
            <html lang="en">
            <head>
                <meta charset="UTF-8">
                <meta name="viewport" content="width=device-width, initial-scale=1.0">
                <title>GrandStay - API Gateway (:8090)</title>
                <link href="https://fonts.googleapis.com/css2?family=Plus+Jakarta+Sans:wght@400;600;700;800&display=swap" rel="stylesheet">
                <style>
                    :root {
                        --primary: #2563eb;
                        --primary-hover: #1d4ed8;
                        --bg: #0f172a;
                        --card: #1e293b;
                        --border: #334155;
                        --text: #f8fafc;
                        --text-muted: #94a3b8;
                        --success: #10b981;
                    }
                    * { box-sizing: border-box; margin: 0; padding: 0; }
                    body {
                        font-family: 'Plus Jakarta Sans', -apple-system, sans-serif;
                        background: var(--bg);
                        color: var(--text);
                        min-height: 100vh;
                        display: flex;
                        align-items: center;
                        justify-content: center;
                        padding: 2rem;
                    }
                    .container {
                        background: var(--card);
                        border: 1px solid var(--border);
                        border-radius: 16px;
                        max-width: 680px;
                        width: 100%;
                        padding: 2.5rem;
                        box-shadow: 0 25px 50px -12px rgba(0,0,0,0.5);
                    }
                    .header {
                        display: flex;
                        align-items: center;
                        justify-content: space-between;
                        border-bottom: 1px solid var(--border);
                        padding-bottom: 1.5rem;
                        margin-bottom: 1.5rem;
                    }
                    .brand {
                        font-size: 1.5rem;
                        font-weight: 800;
                        color: #60a5fa;
                        display: flex;
                        align-items: center;
                        gap: 0.5rem;
                    }
                    .status-pill {
                        background: rgba(16, 185, 129, 0.2);
                        color: var(--success);
                        border: 1px solid rgba(16, 185, 129, 0.4);
                        padding: 0.35rem 0.85rem;
                        border-radius: 9999px;
                        font-size: 0.8rem;
                        font-weight: 700;
                        text-transform: uppercase;
                        letter-spacing: 0.05em;
                        display: flex;
                        align-items: center;
                        gap: 0.4rem;
                    }
                    .pulse {
                        width: 8px;
                        height: 8px;
                        background: var(--success);
                        border-radius: 50%;
                        display: inline-block;
                        box-shadow: 0 0 8px var(--success);
                    }
                    .desc {
                        color: var(--text-muted);
                        font-size: 0.95rem;
                        line-height: 1.6;
                        margin-bottom: 2rem;
                    }
                    .btn-group {
                        display: grid;
                        grid-template-columns: 1fr 1fr;
                        gap: 1rem;
                        margin-bottom: 2rem;
                    }
                    .btn {
                        display: flex;
                        align-items: center;
                        justify-content: center;
                        gap: 0.5rem;
                        padding: 0.85rem 1.25rem;
                        border-radius: 10px;
                        font-weight: 700;
                        font-size: 0.95rem;
                        text-decoration: none;
                        transition: all 0.2s ease;
                        text-align: center;
                    }
                    .btn-primary {
                        background: var(--primary);
                        color: white;
                    }
                    .btn-primary:hover {
                        background: var(--primary-hover);
                        transform: translateY(-2px);
                    }
                    .btn-secondary {
                        background: #334155;
                        color: #f8fafc;
                    }
                    .btn-secondary:hover {
                        background: #475569;
                        transform: translateY(-2px);
                    }
                    .routes-title {
                        font-size: 0.85rem;
                        text-transform: uppercase;
                        color: var(--text-muted);
                        letter-spacing: 0.05em;
                        font-weight: 700;
                        margin-bottom: 0.75rem;
                    }
                    .routes-list {
                        display: flex;
                        flex-direction: column;
                        gap: 0.5rem;
                    }
                    .route-item {
                        display: flex;
                        justify-content: space-between;
                        background: rgba(15, 23, 42, 0.6);
                        border: 1px solid var(--border);
                        padding: 0.65rem 1rem;
                        border-radius: 8px;
                        font-size: 0.88rem;
                    }
                    .route-path {
                        font-family: monospace;
                        color: #93c5fd;
                        font-weight: 600;
                    }
                    .route-target {
                        color: var(--text-muted);
                    }
                </style>
            </head>
            <body>
                <div class="container">
                    <div class="header">
                        <div class="brand">
                            <span>🏨 GrandStay API Gateway</span>
                        </div>
                        <div class="status-pill">
                            <span class="pulse"></span> Online (:8090)
                        </div>
                    </div>

                    <p class="desc">
                        You have connected to the central <strong>Spring Cloud API Gateway (Port 8090)</strong>. 
                        It provides routing, load balancing, and CORS mediation across all microservices. 
                        To access the user-facing web application, please open the React Frontend below.
                    </p>

                    <div class="btn-group">
                        <a href="http://localhost:5173" class="btn btn-primary" target="_blank">
                            🚀 Launch React Frontend (:5173)
                        </a>
                        <a href="http://localhost:8761" class="btn btn-secondary" target="_blank">
                            🔍 Eureka Dashboard (:8761)
                        </a>
                    </div>

                    <div class="routes-title">Configured Gateway Proxy Routes</div>
                    <div class="routes-list">
                        <div class="route-item">
                            <a href="/api/properties" class="route-path" style="text-decoration:none;">/api/properties</a>
                            <span class="route-target">→ property-service (:8082)</span>
                        </div>
                        <div class="route-item">
                            <a href="/api/rooms" class="route-path" style="text-decoration:none;">/api/rooms</a>
                            <span class="route-target">→ room-service (:8083)</span>
                        </div>
                        <div class="route-item">
                            <span class="route-path">/api/bookings/**</span>
                            <span class="route-target">→ booking-service (:8084)</span>
                        </div>
                        <div class="route-item">
                            <span class="route-path">/api/users/**</span>
                            <span class="route-target">→ user-service (:8081)</span>
                        </div>
                        <div class="route-item">
                            <span class="route-path">/api/notifications/**</span>
                            <span class="route-target">→ notification-service (:8085)</span>
                        </div>
                        <div class="route-item">
                            <span class="route-path">/api/ai/**</span>
                            <span class="route-target">→ ai-recommendation-service (:8086)</span>
                        </div>
                    </div>
                </div>
            </body>
            </html>
            """;
        return Mono.just(html);
    }
}
