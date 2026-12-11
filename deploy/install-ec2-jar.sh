#!/usr/bin/env bash
set -euo pipefail

if [[ $# -ne 6 ]]; then
  echo "Usage: $0 REGION BUCKET RELEASE_KEY SHA256 QUEUE_URL {public-web|CAPTURE_ORIGINS}" >&2
  exit 2
fi

region=$1
bucket=$2
key=$3
checksum=$4
queue=$5
origins=$6

[[ $region =~ ^[a-z]{2}-[a-z]+-[0-9]+$ ]]
[[ $bucket =~ ^[a-z0-9][a-z0-9.-]{1,61}[a-z0-9]$ ]]
[[ $key =~ ^releases/devatlas/[a-f0-9]{64}\.jar$ && $key == "releases/devatlas/$checksum.jar" ]]
[[ $checksum =~ ^[a-f0-9]{64}$ ]]
[[ $queue =~ ^https://sqs\.[a-z0-9-]+\.amazonaws\.com/[0-9]{12}/[A-Za-z0-9_-]+$ ]]
public_web=false
if [[ $origins == public-web ]]; then
  public_web=true
  origins=''
else
  [[ $origins =~ ^https://[A-Za-z0-9.-]+(,https://[A-Za-z0-9.-]+)*$ ]]
fi

if ! rpm -q java-21-amazon-corretto-headless >/dev/null; then
  dnf install -y java-21-amazon-corretto-headless
fi
getent passwd devatlas >/dev/null || useradd --system --home-dir /opt/devatlas --shell /sbin/nologin devatlas
install -d -m 0755 /opt/devatlas/releases
install -d -m 0750 /etc/devatlas

release="/opt/devatlas/releases/$checksum.jar"
if [[ ! -f $release ]]; then
  tmp=$(mktemp /opt/devatlas/releases/.incoming.XXXXXX)
  trap 'rm -f -- "$tmp"' EXIT
  aws s3api get-object --region "$region" --bucket "$bucket" --key "$key" "$tmp" > /dev/null
  printf '%s  %s\n' "$checksum" "$tmp" | sha256sum --check --status
  chmod 0644 "$tmp"
  mv -T "$tmp" "$release"
fi
printf '%s  %s\n' "$checksum" "$release" | sha256sum --check --status
ln -sfn "$release" /opt/devatlas/app.jar

umask 027
cat >/etc/devatlas/runtime.env <<EOF
DEVATLAS_CAPTURE_ENABLED=true
CAPTURE_QUEUE_URL=$queue
CAPTURE_BUCKET=$bucket
CAPTURE_QUEUE_REGION=$region
CAPTURE_S3_REGION=$region
CAPTURE_PUBLIC_WEB=$public_web
CAPTURE_ALLOWED_ORIGINS=$origins
EOF

cat >/etc/systemd/system/devatlas.service <<'EOF'
[Unit]
Description=DevAtlas
After=network-online.target
Wants=network-online.target

[Service]
User=devatlas
WorkingDirectory=/opt/devatlas
EnvironmentFile=/etc/devatlas/runtime.env
ExecStart=/usr/bin/java -Xmx320m -jar /opt/devatlas/app.jar
Restart=on-failure
RestartSec=5s
NoNewPrivileges=true
PrivateTmp=true
ProtectSystem=strict
ProtectHome=true
MemoryMax=650M

[Install]
WantedBy=multi-user.target
EOF

systemctl daemon-reload
systemctl enable devatlas
systemctl restart devatlas
for attempt in {1..90}; do
  if curl --fail --silent --max-time 3 http://127.0.0.1:8080/actuator/health; then
    exit 0
  fi
  sleep 2
done
journalctl -u devatlas -n 30 --no-pager
exit 1
