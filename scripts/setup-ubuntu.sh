#!/usr/bin/env bash
# Installs and starts the AccessBus laboratory on Ubuntu 22.04 or later in one go: Docker, the
# repository and its four services (Mosquitto, Node-RED, API and PostgreSQL). TESTING.md
# explains it step by step, together with the network around the virtual machine.
#
# Run it as your normal user (it asks for your sudo password once):
#
#   wget -qO setup-ubuntu.sh https://raw.githubusercontent.com/Triple-David-IoT/accesiblebus-android/develop/scripts/setup-ubuntu.sh
#   bash setup-ubuntu.sh
#
# Running it again updates the repository and restarts the services. The data is kept.
#
# Optional environment variables:
#   ACCESSBUS_DIR     where to clone the repository (default: ~/accesiblebus-android)
#   ACCESSBUS_BRANCH  branch to use (default: develop)

set -Eeuo pipefail

REPO_URL="https://github.com/Triple-David-IoT/accesiblebus-android.git"
BRANCH="${ACCESSBUS_BRANCH:-develop}"
DIR="${ACCESSBUS_DIR:-$HOME/accesiblebus-android}"
# Ports the laboratory publishes. PostgreSQL (5432) only on 127.0.0.1, but it still needs it.
PORTS=(1883 1880 8000 5432)
OUR_CONTAINERS=" mosquitto_service nodered_service api_service postgres_service "

step() { printf '\n\033[1;34m==> %s\033[0m\n' "$*"; }
info() { printf '    %s\n' "$*"; }
fail() {
  printf '\n\033[1;31mERROR: %s\033[0m\n' "$*" >&2
  exit 1
}
trap 'fail "the command \"$BASH_COMMAND\" failed (line $LINENO). Fix the cause and run the script again."' ERR

# ---------------------------------------------------------------------------------------------
step "Checking the system"
[ "$(id -u)" -ne 0 ] || fail "run it as your normal user, without sudo: bash setup-ubuntu.sh"
. /etc/os-release
[ "${ID:-}" = ubuntu ] || fail "this script is for Ubuntu; this system is ${PRETTY_NAME:-unknown}"
[ "${VERSION_ID%%.*}" -ge 22 ] || fail "Ubuntu 22.04 or later is needed; this system is $PRETTY_NAME"
info "$PRETTY_NAME"
sudo true || fail "your user needs sudo rights"
# Keep sudo valid while the images are built, which can take several minutes.
(while kill -0 "$$" 2>/dev/null; do sudo -n true 2>/dev/null || true; sleep 50; done) &

apt_install() {
  sudo DEBIAN_FRONTEND=noninteractive apt-get -o DPkg::Lock::Timeout=600 install -y -q "$@"
}

# ---------------------------------------------------------------------------------------------
step "Installing Docker, Git, curl and the MQTT command-line clients"
missing=()
for pkg in git curl mosquitto-clients; do
  dpkg -s "$pkg" >/dev/null 2>&1 || missing+=("$pkg")
done
# Docker from docker.com (docker-ce) has its own package names for Compose and Buildx.
if dpkg -s docker-ce >/dev/null 2>&1; then
  compose=docker-compose-plugin buildx=docker-buildx-plugin
else
  compose=docker-compose-v2 buildx=docker-buildx
  command -v docker >/dev/null || missing+=(docker.io)
fi
sudo docker compose version >/dev/null 2>&1 || missing+=("$compose")
sudo docker buildx version >/dev/null 2>&1 || missing+=("$buildx")
if [ ${#missing[@]} -gt 0 ]; then
  info "installing: ${missing[*]}"
  sudo apt-get -o DPkg::Lock::Timeout=600 update -q
  apt_install "${missing[@]}"
else
  info "everything is already installed"
fi
if systemctl cat docker.service >/dev/null 2>&1; then
  sudo systemctl enable --now docker >/dev/null 2>&1
fi
# So that "docker" works without sudo from the next login on.
getent group docker >/dev/null && sudo usermod -aG docker "$USER"
info "$(sudo docker --version), Compose $(sudo docker compose version --short)"

# ---------------------------------------------------------------------------------------------
step "Freeing ports ${PORTS[*]}"
# The MDP virtual machine runs its own Mosquitto on 1883, which would take the port of the
# laboratory broker. A service on one of these ports is stopped and disabled; anything else
# has to be stopped by hand.
stopped=()
for port in "${PORTS[@]}"; do
  owner=$(sudo docker ps --filter "publish=$port" --format '{{.Names}}' | head -n1)
  if [ -n "$owner" ]; then
    [[ "$OUR_CONTAINERS" == *" $owner "* ]] && { info "$port: $owner (this laboratory)"; continue; }
    fail "port $port is used by the Docker container \"$owner\". Stop it with: sudo docker stop $owner"
  fi
  pid=$(sudo ss -Hltnp "sport = :$port" | grep -o 'pid=[0-9]*' | head -n1 | cut -d= -f2 || true)
  if [ -z "$pid" ]; then
    info "$port: free"
    continue
  fi
  name=$(ps -o comm= -p "$pid" || true)
  unit=$(ps -o unit= -p "$pid" | tr -d ' ' || true)
  if [[ "$unit" == *.service && "$unit" != user@* ]]; then
    sudo systemctl disable --now "$unit" >/dev/null 2>&1
    stopped+=("$unit")
    info "$port: stopped and disabled the service $unit ($name)"
  else
    fail "port $port is used by the program \"$name\" (process $pid). Close it, or stop it with: kill $pid"
  fi
done

# ---------------------------------------------------------------------------------------------
step "Getting the repository"
here=$(cd "$(dirname "${BASH_SOURCE[0]}")/.." 2>/dev/null && pwd || true)
if [ -n "$here" ] && [ -f "$here/docker-compose.yml" ] && [ -d "$here/.git" ]; then
  DIR="$here"
  info "using this copy: $DIR"
elif [ -d "$DIR/.git" ]; then
  info "updating $DIR"
  git -C "$DIR" fetch -q origin "$BRANCH" && git -C "$DIR" checkout -q "$BRANCH" &&
    git -C "$DIR" merge -q --ff-only "origin/$BRANCH" ||
    info "could not update it (local changes?): using it as it is"
else
  git clone -q --branch "$BRANCH" "$REPO_URL" "$DIR"
  info "cloned into $DIR"
fi
cd "$DIR"
info "version: $(git log -1 --format='%h %s')"
if [ ! -f .env ]; then
  cp .env.example .env
  info "created .env from .env.example"
fi

# ---------------------------------------------------------------------------------------------
step "Building and starting the services (the first time takes a few minutes)"
sudo docker compose up -d --build --quiet-pull

wait_for() {  # wait_for NAME URL
  for _ in $(seq 1 90); do
    curl -fsS -o /dev/null "$2" 2>/dev/null && { info "$1: OK"; return 0; }
    sleep 2
  done
  fail "$1 does not answer at $2. See its log: cd $DIR && sudo docker compose logs"
}
wait_for "API" "http://localhost:8000/health"
wait_for "Node-RED" "http://localhost:1880/"
mosquitto_pub -h localhost -t accessbus/setup-check -m ok -q 1 ||
  fail "Mosquitto does not accept connections on localhost:1883"
info "Mosquitto: OK"

if sudo ufw status 2>/dev/null | grep -q "Status: active"; then
  sudo ufw allow 1883,1880,8000/tcp >/dev/null
  info "firewall (ufw): ports 1883, 1880 and 8000 allowed"
fi

# ---------------------------------------------------------------------------------------------
# IPv4 addresses of the machine, without the internal networks of Docker.
read -ra ips <<<"$(ip -4 -o addr show scope global |
  awk '$2 !~ /^(docker|br-|veth)/ { sub("/.*", "", $4); printf "%s ", $4 }')"
nat=false
for ip in "${ips[@]}"; do [[ "$ip" == 10.0.2.* ]] && nat=true; done

step "The AccessBus laboratory is running"
cat <<EOF
    In this virtual machine:
      API (Swagger)        http://localhost:8000/docs
      Node-RED dashboard   http://localhost:1880/dashboard
      Node-RED editor      http://localhost:1880
      MQTT broker          localhost:1883 (anonymous)
    Addresses of this machine: ${ips[*]}
EOF

if $nat; then
  cat <<'EOF'

    This machine uses the VirtualBox NAT network: the phone and the ramp board cannot reach it
    directly. On the computer that runs VirtualBox, forward ports 8000, 1880 and 1883 to it
    (TESTING.md, section 3.3). With the machine running, in a terminal of that computer:

      VBoxManage controlvm "VM NAME" natpf1 "accessbus-api,tcp,,8000,,8000"
      VBoxManage controlvm "VM NAME" natpf1 "accessbus-nodered,tcp,,1880,,1880"
      VBoxManage controlvm "VM NAME" natpf1 "accessbus-mqtt,tcp,,1883,,1883"

    (VBoxManage list runningvms shows the name. If port 1883 is already forwarded, the last
    line says so: that is fine.) The phone and the board then use the IP address of that
    computer: 192.168.137.1 on the Windows mobile hotspot.
EOF
else
  info ""
  info "The phone and the ramp board use the address of this machine on their network."
fi

cat <<EOF

    From $DIR:
      sudo docker compose ps          state of the services
      sudo docker compose logs -f     their logs (Ctrl+C to leave)
      bash scripts/reset.sh           new demo trip
      sudo docker compose down        stop them (the data is kept)
EOF
if [ ${#stopped[@]} -gt 0 ]; then
  cat <<EOF

    Stopped and disabled because they used the same ports: ${stopped[*]}
    To use them again after "sudo docker compose down": sudo systemctl enable --now ${stopped[*]}
EOF
fi
