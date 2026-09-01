output "alb_dns_name" {
  description = "ALB DNS 이름 — 기존 13.125.210.6 대신 이 주소로 클라이언트/도메인을 갱신해야 함"
  value       = aws_lb.backend.dns_name
}

output "alb_arn" {
  value = aws_lb.backend.arn
}

output "waf_web_acl_arn" {
  value = aws_wafv2_web_acl.backend.arn
}
