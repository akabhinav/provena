data "aws_iam_policy_document" "pod_trust" {
  statement {
    actions = ["sts:AssumeRole", "sts:TagSession"]
    principals {
      type        = "Service"
      identifiers = ["pods.eks.amazonaws.com"]
    }
  }
}

resource "aws_iam_role" "pod" {
  for_each           = toset(["services", "disks"])
  name               = "${local.name}-${each.key}"
  assume_role_policy = data.aws_iam_policy_document.pod_trust.json
}

resource "aws_iam_role_policy_attachment" "disks" {
  role       = aws_iam_role.pod["disks"].name
  policy_arn = "arn:aws:iam::aws:policy/service-role/AmazonEBSCSIDriverPolicy"
}

# The services may use the files of their own cell, and nothing else in the cloud account.
data "aws_iam_policy_document" "services" {
  statement {
    actions   = ["s3:GetObject", "s3:PutObject", "s3:DeleteObject"]
    resources = ["${aws_s3_bucket.objects.arn}/*"]
  }
  statement {
    actions   = ["s3:ListBucket"]
    resources = [aws_s3_bucket.objects.arn]
  }
  statement {
    actions   = ["kms:Decrypt", "kms:GenerateDataKey"]
    resources = [aws_kms_key.main.arn]
  }
}

resource "aws_iam_role_policy" "services" {
  name   = "files"
  role   = aws_iam_role.pod["services"].id
  policy = data.aws_iam_policy_document.services.json
}

resource "aws_eks_pod_identity_association" "services" {
  cluster_name    = aws_eks_cluster.main.name
  namespace       = "provena"
  service_account = "provena"
  role_arn        = aws_iam_role.pod["services"].arn
}

resource "aws_ecr_repository" "images" {
  for_each = toset([
    "studio-web", "studio-api", "agent-runtime", "tool-gateway", "model-gateway", "knowledge",
    "sandbox-manager", "sandbox-code", "sandbox-browser",
  ])
  name                 = "${local.name}/${each.key}"
  image_tag_mutability = "IMMUTABLE"
  image_scanning_configuration { scan_on_push = true }
}
