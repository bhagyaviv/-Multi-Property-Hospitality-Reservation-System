variable "aws_region" {
  description = "AWS region for GrandStay deployment"
  type        = string
  default     = "ap-south-1"
}

variable "project_name" {
  description = "Project prefix for resource naming"
  type        = string
  default     = "grandstay"
}

variable "ec2_instance_type" {
  description = "EC2 instance type for Docker Compose host"
  type        = string
  default     = "t3.medium"
}

variable "ssh_key_name" {
  description = "Optional EC2 key pair name for SSH access"
  type        = string
  default     = ""
}

variable "allowed_ssh_cidr" {
  description = "CIDR block allowed for SSH access"
  type        = string
  default     = "0.0.0.0/0"
}

variable "enable_rds" {
  description = "Set true to provision Amazon RDS MySQL 8.0 (incurs RDS charges); false uses containerized MySQL"
  type        = bool
  default     = false
}

variable "rds_instance_class" {
  description = "RDS instance class when enable_rds is true"
  type        = string
  default     = "db.t3.micro"
}

variable "db_username" {
  description = "RDS master username"
  type        = string
  default     = "admin"
}

variable "db_password" {
  description = "RDS master password (supply via TF_VAR_db_password)"
  type        = string
  sensitive   = true
  default     = "ChangeMeInProd123!"
}

variable "service_names" {
  description = "ECR repositories for GrandStay microservices and frontend"
  type        = list(string)
  default = [
    "eureka-server",
    "api-gateway",
    "user-service",
    "property-service",
    "room-service",
    "booking-service",
    "notification-service",
    "ai-recommendation-service",
    "frontend"
  ]
}
