output "helm_values" {
  description = "Save this as deploy/argocd/values-<cell>.yaml: tofu output -raw helm_values"
  value = yamlencode({
    image = { registry = trimsuffix(aws_ecr_repository.images["studio-api"].repository_url, "/studio-api") }
    settings = {
      DB_HOST        = aws_db_instance.main.address
      VALKEY_URL     = "rediss://${aws_elasticache_replication_group.main.primary_endpoint_address}:6379"
      STORAGE_BUCKET = aws_s3_bucket.objects.bucket
      AWS_REGION     = var.region
    }
  })
}

output "database_password_secret" {
  description = "The place of the first password of the database, for docs/runbooks/first-install.md"
  value       = aws_db_instance.main.master_user_secret[0].secret_arn
}
