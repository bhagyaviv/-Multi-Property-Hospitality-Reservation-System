output "app_public_ip" {
  description = "Public IP of the GrandStay EC2 Docker host"
  value       = aws_instance.docker_host.public_ip
}

output "frontend_url" {
  description = "GrandStay Frontend URL"
  value       = "http://${aws_instance.docker_host.public_ip}/"
}

output "api_gateway_url" {
  description = "GrandStay API Gateway URL"
  value       = "http://${aws_instance.docker_host.public_ip}:8090"
}

output "ecr_repository_urls" {
  description = "ECR repository URLs by service"
  value       = { for k, r in aws_ecr_repository.services : k => r.repository_url }
}

output "rds_endpoint" {
  description = "RDS MySQL endpoint (if enable_rds = true)"
  value       = var.enable_rds ? aws_db_instance.mysql[0].endpoint : "Containerized MySQL on Docker host"
}
