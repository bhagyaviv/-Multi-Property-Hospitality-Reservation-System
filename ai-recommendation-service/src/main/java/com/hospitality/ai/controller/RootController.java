package com.hospitality.ai.controller;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class RootController {

    @GetMapping(value = {"/", "/actuator/info", "/actuator/health"}, produces = MediaType.TEXT_HTML_VALUE)
    public String statusHtml() {
        return """
            <!DOCTYPE html>
            <html lang="en">
            <head>
                <meta charset="UTF-8">
                <title>AI Recommendation Service (:8086) - GrandStay</title>
                <style>
                    body { font-family: -apple-system, sans-serif; background: #0f172a; color: #f8fafc; display: flex; align-items: center; justify-content: center; min-height: 100vh; margin: 0; }
                    .card { background: #1e293b; border: 1px solid #334155; border-radius: 16px; padding: 2rem; max-width: 560px; width: 100%; }
                    .badge { background: rgba(16,185,129,0.2); color: #10b981; padding: 0.25rem 0.75rem; border-radius: 999px; font-size: 0.8rem; font-weight: 700; }
                </style>
            </head>
            <body>
                <div class="card">
                    <span class="badge">UP • PORT 8086</span>
                    <h2>GrandStay AI Travel &amp; Hotel Recommendation Service</h2>
                    <p style="color:#94a3b8;">Endpoints: POST /api/ai/chat, POST /api/ai/compare, GET /api/ai/status</p>
                </div>
            </body>
            </html>
            """;
    }
}
