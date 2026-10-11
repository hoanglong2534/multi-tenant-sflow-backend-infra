kubectl apply -f deployment.yaml

kubectl apply -f service.yaml
kubectl apply -f ingress-traefik.yaml
kubectl apply -f ../cloudflare-tunnel.yaml

kubectl rollout restart deployment/nginx-deployment-test
