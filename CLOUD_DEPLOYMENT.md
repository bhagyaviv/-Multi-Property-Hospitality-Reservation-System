# GrandStay Cloud Deployment & Infrastructure Guide

## 1. Local Container Orchestration (Docker Compose)
1. Copy `.env.example` to `.env` and configure secrets (`JWT_SECRET`, `DB_PASSWORD`, optional `MAIL_*` and `GEMINI_API_KEY`).
2. Build and launch all 10 containers (MySQL 8.0 + 8 Java microservices + React Nginx frontend):
   ```bash
   docker compose up --build -d
   docker compose ps
   ```
3. Verify health:
   - Eureka Dashboard: `http://localhost:8761`
   - API Gateway: `http://localhost:8090`
   - React Frontend (Nginx): `http://localhost:3000`
4. Tear down cleanly:
   ```bash
   docker compose down -v
   ```

---

## 2. AWS Infrastructure as Code (Terraform)
Located in `terraform/`:
- `main.tf`: VPC (`10.20.0.0/16`), public subnets, Internet Gateway, Security Groups, 9 Amazon ECR repositories, Amazon Linux 2023 EC2 Docker host, and optional RDS MySQL 8.0 (`enable_rds = false` by default to avoid unnecessary charges).
- `variables.tf`: Region (`ap-south-1`), instance type (`t3.medium`), `enable_rds`, and ECR service list.
- `outputs.tf`: Public IP, Frontend URL, API Gateway URL, ECR repository URLs, and RDS endpoint.

### Safe Validation Commands (Zero Cost)
```bash
cd terraform
terraform fmt -check
terraform init -backend=false
terraform validate
```

### Provisioning & Teardown (Requires Explicit Approval & AWS Credentials)
```bash
cp terraform.tfvars.example terraform.tfvars
terraform init
terraform plan
# Review estimated costs before applying:
terraform apply
# Always destroy after faculty evaluation to stop hourly charges:
terraform destroy
```

---

## 3. Cost Considerations
- **EC2 `t3.medium` (Docker Compose host):** ~\$0.04/hr (destroy immediately after demo).
- **Optional RDS `db.t3.micro` (`enable_rds = true`):** ~\$12–\$16/month if outside Free Tier; keep `enable_rds = false` for low-cost student demos.
- **No NAT Gateway:** Public subnets + strict Security Groups avoid ~\$32/month NAT Gateway charges.
