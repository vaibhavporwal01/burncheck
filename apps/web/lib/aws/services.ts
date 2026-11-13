import {
  Box,
  Cloud,
  Database,
  FileText,
  Globe,
  HardDrive,
  KeyRound,
  Link2,
  Lock,
  Mail,
  Package,
  Server,
  Shield,
  Zap,
  type LucideIcon,
} from "lucide-react";

/** Display label and icon per service code used in the API (`Resource.service`). */
const SERVICES: Record<string, { label: string; icon: LucideIcon }> = {
  eks: { label: "EKS", icon: Box },
  vpc: { label: "VPC", icon: Globe },
  ec2: { label: "EC2", icon: Server },
  eip: { label: "Elastic IP", icon: Link2 },
  ebs: { label: "EBS", icon: HardDrive },
  logs: { label: "CloudWatch", icon: FileText },
  s3: { label: "S3", icon: Database },
  cloudfront: { label: "CloudFront", icon: Cloud },
  acm: { label: "ACM", icon: Lock },
  lambda: { label: "Lambda", icon: Zap },
  dynamodb: { label: "DynamoDB", icon: Database },
  sns: { label: "SNS", icon: Mail },
  sqs: { label: "SQS", icon: Mail },
  ecr: { label: "ECR", icon: Package },
  apigateway: { label: "API Gateway", icon: Globe },
  cognito: { label: "Cognito", icon: KeyRound },
  iam: { label: "IAM", icon: Shield },
  billing: { label: "Billing", icon: FileText },
  elb: { label: "Load balancer", icon: Globe },
  sagemaker: { label: "SageMaker", icon: Server },
};

export function serviceLabel(code: string): string {
  return SERVICES[code]?.label ?? code.toUpperCase();
}

export function serviceIcon(code: string): LucideIcon {
  return SERVICES[code]?.icon ?? Box;
}
