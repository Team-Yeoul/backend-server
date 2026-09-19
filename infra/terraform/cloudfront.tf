# 도메인/ACM 인증서 없이 HTTPS를 제공하기 위해 CloudFront를 ALB 앞에 둔다.
# CloudFront의 기본 도메인(*.cloudfront.net)은 소유권 검증 없이 AWS가 자체 인증서를 붙여준다.
# 브라우저(Amplify 프론트)는 이 HTTPS 주소만 호출하므로 Mixed Content 문제가 사라지고,
# CloudFront -> ALB 구간은 AWS 내부망이라 HTTP 그대로 둬도 된다.

resource "aws_cloudfront_distribution" "backend" {
  enabled = true
  comment = "MetaMe backend API (HTTPS edge for ALB, no custom domain needed)"

  # WAF Web ACL 연결 (HIGH 보안 이슈 해결)
  web_acl_id = aws_wafv2_web_acl.backend.arn

  origin {
    domain_name = aws_lb.backend.dns_name
    origin_id   = "backend-alb"

    custom_origin_config {
      http_port              = 80
      https_port             = 443
      # TODO: 도메인 구매 후 HTTPS로 변경 (origin_protocol_policy = "https-only", origin_ssl_protocols = ["TLSv1.2", "TLSv1.3"])
      origin_protocol_policy = "http-only"
      origin_ssl_protocols   = ["TLSv1.2", "TLSv1.3"]
    }
  }

  default_cache_behavior {
    target_origin_id       = "backend-alb"
    viewer_protocol_policy = "https-only"

    allowed_methods = ["GET", "HEAD", "OPTIONS", "PUT", "POST", "PATCH", "DELETE"]
    cached_methods  = ["GET", "HEAD"]

    # managed-CachingDisabled — API 응답은 캐시하지 않음
    cache_policy_id = "4135ea2d-6df8-44a3-9df3-4b5a84be39ad"
    # managed-AllViewerExceptHostHeader — 인증 헤더/쿠키/쿼리스트링을 전부 오리진으로 전달
    origin_request_policy_id = "b689b0a8-53d0-40ab-baf2-68738e2966ac"
  }

  restrictions {
    geo_restriction {
      restriction_type = "none"
    }
  }

  viewer_certificate {
    cloudfront_default_certificate = true
    # 최신 TLS 버전만 사용 (HIGH 보안 이슈: outdated SSL/TLS 해결)
    minimum_protocol_version = "TLSv1.2_2021"
  }

  tags = {
    Name = "${var.name_prefix}-cdn"
  }
}

output "cloudfront_domain_name" {
  description = "프론트엔드(NEXT_PUBLIC_API_BASE_URL 등)에서 사용할 HTTPS 백엔드 주소"
  value       = "https://${aws_cloudfront_distribution.backend.domain_name}"
}
