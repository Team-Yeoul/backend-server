# EC2 인스턴스가 Bedrock Runtime(Claude 모델 호출)을 쓸 수 있도록 권한 부여.
# 애플리케이션은 API 키 대신 이 IAM 역할의 자격증명 체인을 사용한다(global/ai/BedrockClaudeClient).
# 최소 권한 원칙: 오직 global.anthropic.claude-sonnet-5 모델만 호출 가능하도록 제한.

resource "aws_iam_role_policy" "ec2_bedrock" {
  name = "MetameBedrockInvokePolicy"
  role = data.aws_iam_role.ec2.id

  policy = jsonencode({
    Version = "2012-10-17"
    Statement = [
      {
        Sid    = "InvokeClaudeSonnet5Only"
        Effect = "Allow"
        Action = [
          "bedrock:InvokeModel",
          "bedrock:InvokeModelWithResponseStream"
        ]
        Resource = "arn:aws:bedrock:${var.aws_region}::foundation-model/anthropic.claude-sonnet-5"
      }
    ]
  })
}
