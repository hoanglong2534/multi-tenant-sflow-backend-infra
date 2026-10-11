# Tạo namespace (nếu có rồi thì bỏ qua không báo lỗi)
kubectl create namespace sflow-postgres-namespace --dry-run=client -o yaml | kubectl apply -f -

# Áp dụng cấu hình cụm Postgres
kubectl apply -f cluster-postgres.yaml