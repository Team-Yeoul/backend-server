# EC2 인스턴스가 Bedrock Runtime(Claude 모델 호출)을 쓸 수 있도록 권한 부여.
# 애플리케이션은 API 키 대신 이 IAM 역할의 자격증명 체인을 사용한다(global/ai/BedrockClaudeClient).

resource "aws_iam_role_policy" "ec2_bedrock" {
  name = "MetameBedrockInvokePolicy"
  role = data.aws_iam_role.ec2.id

  policy = jsonencode({
    Version = "2012-10-17"
    Statement = [
      {
        Sid    = "InvokeClaudeOnBedrock"
        Effect = "Allow"
        Action = [
          "bedrock:InvokeModel",
          "bedrock:InvokeModelWithResponseStream"
        ]
        # 모델/추론 프로필 단위로 최소 권한을 주기 어려워 계정 내 모든 foundation-model 호출을 허용.
        # 필요하면 특정 모델 ARN으로 좁힐 것.
        Resource = "*"
      }
    ]
  })
}
