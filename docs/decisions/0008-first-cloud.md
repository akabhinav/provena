# 8. AWS in Mumbai for the first cell

**Status: assumed.** The plan left the cloud open. The files in `deploy/tofu` use AWS and `ap-south-1`, because the first
customers and the first example are in India. This is a guess that the owner still has to confirm.

**If it changes.** Only `deploy/tofu` knows about AWS. The services need PostgreSQL 18 with pgvector, a Redis-style cache,
an S3-style bucket, and Kubernetes. Every large cloud has them.
