# CareerAgent AI - Infrastructure & Deployment Guide

## Overview

This directory contains all infrastructure configurations for deploying CareerAgent AI to Kubernetes.

## Architecture

```
┌─────────────────────────────────────────────────────────────┐
│                        Ingress (NGINX)                       │
│              SSL Termination + Rate Limiting                │
└────────────┬────────────────────────────────────────────────┘
             │
    ┌────────┴────────┬──────────────┬──────────────┐
    │                 │              │              │
┌───▼────┐    ┌──────▼──────┐ ┌────▼─────┐ ┌──────▼──────┐
│  Auth  │    │   Resume    │ │Matching  │ │Application  │
│Service │    │   Service   │ │ Service  │ │  Service    │
│:8081   │    │   :8082     │ │  :8083   │ │   :8084     │
└────────┘    └─────────────┘ └──────────┘ └─────────────┘
    │                                               │
    └──────────────┬────────────────────────────────┘
                   │
            ┌──────▼──────┐
            │    Audit    │
            │   Service   │
            │   :8085     │
            └─────────────┘
```

## Directory Structure

```
infrastructure/
├── kubernetes/
│   ├── services/          # Service deployments
│   ├── ingress/           # Ingress configuration
│   ├── config/            # ConfigMaps and Secrets
│   └── kustomization.yaml # Kustomize configuration
├── docker/                # Dockerfiles
└── README.md             # This file
```

## Prerequisites

- Kubernetes cluster (1.24+)
- kubectl configured
- Docker
- Helm (optional)

## Quick Start

### 1. Create Namespace

```bash
kubectl apply -f kubernetes/ingress/ingress.yaml
```

### 2. Apply Secrets

Edit `kubernetes/config/secrets.yaml` with your actual values, then:

```bash
kubectl apply -f kubernetes/config/secrets.yaml
```

### 3. Deploy Services

```bash
kubectl apply -f kubernetes/services/
```

### 4. Apply Ingress

```bash
kubectl apply -f kubernetes/ingress/ingress.yaml
```

## Services

| Service | Port | Replicas | Resources |
|---------|------|----------|-----------|
| auth-service | 8081 | 2 | 512Mi-1Gi, 250m-500m |
| resume-service | 8082 | 2 | 1Gi-2Gi, 500m-1000m |
| matching-service | 8083 | 2 | 512Mi-1Gi, 250m-500m |
| application-service | 8084 | 2 | 512Mi-1Gi, 250m-500m |
| audit-service | 8085 | 2 | 512Mi-1Gi, 250m-500m |

## Configuration

### Environment Variables

All services use the following environment variables:

- `DB_HOST` - PostgreSQL host
- `DB_PORT` - PostgreSQL port (default: 5432)
- `DB_NAME` - Database name
- `DB_USERNAME` - Database username
- `DB_PASSWORD` - Database password
- `JWT_SECRET` - JWT signing secret
- `REDIS_HOST` - Redis host
- `REDIS_PORT` - Redis port (default: 6379)

### Secrets

Secrets are stored in Kubernetes Secrets:

```bash
# Create secrets manually
kubectl create secret generic db-credentials \
  --from-literal=host=postgres.example.com \
  --from-literal=port=5432 \
  --from-literal=name=careeragent \
  --from-literal=username=postgres \
  --from-literal=password=your-password \
  -n careeragent
```

## Monitoring

### Health Checks

All services expose health endpoints:

```
GET /actuator/health
```

### Prometheus Metrics

```
GET /actuator/prometheus
```

## Scaling

### Horizontal Pod Autoscaler

```yaml
apiVersion: autoscaling/v2
kind: HorizontalPodAutoscaler
metadata:
  name: auth-service-hpa
spec:
  scaleTargetRef:
    apiVersion: apps/v1
    kind: Deployment
    name: auth-service
  minReplicas: 2
  maxReplicas: 10
  metrics:
    - type: Resource
      resource:
        name: cpu
        target:
          type: Utilization
          averageUtilization: 70
```

## Troubleshooting

### Check Pod Status

```bash
kubectl get pods -n careeragent
kubectl describe pod <pod-name> -n careeragent
kubectl logs <pod-name> -n careeragent
```

### Check Service Endpoints

```bash
kubectl get svc -n careeragent
kubectl get ingress -n careeragent
```

### Rolling Update

```bash
kubectl rollout restart deployment/auth-service -n careeragent
kubectl rollout status deployment/auth-service -n careeragent
```

## Security

- All services run as non-root user
- Secrets are encrypted at rest
- TLS termination at ingress
- Network policies (optional)
- Pod security policies (optional)

## CI/CD

See `.github/workflows/ci-cd.yml` for automated deployment pipeline.

## Support

For issues, contact: devops@careeragent.ai
