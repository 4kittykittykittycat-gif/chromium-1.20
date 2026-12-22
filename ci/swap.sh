#!/bin/bash
# The TeaVM links need more memory than a free runner has: compressed RAM swap first, then disk swap.
# takes two minutes, so not while everything else waits for it
nohup sudo ionice -c3 rm -rf /usr/share/dotnet /usr/local/lib/android /opt/ghc /opt/hostedtoolcache/CodeQL > /dev/null 2>&1 &
sudo swapoff -a || true
if sudo modprobe zram num_devices=1 2>/dev/null; then
  echo lz4 | sudo tee /sys/block/zram0/comp_algorithm >/dev/null || true
  echo 14G | sudo tee /sys/block/zram0/disksize >/dev/null
  sudo mkswap /dev/zram0 >/dev/null && sudo swapon -p 100 /dev/zram0
fi
sudo fallocate -l 24G /mnt/ci.swap && sudo chmod 600 /mnt/ci.swap && sudo mkswap /mnt/ci.swap >/dev/null && sudo swapon -p 10 /mnt/ci.swap
sudo sysctl -q vm.swappiness=150 || sudo sysctl -q vm.swappiness=100
sudo sysctl -q vm.page-cluster=0
for p in $(pgrep -f 'Runner\.(Listener|Worker)'); do echo -1000 | sudo tee /proc/$p/oom_score_adj >/dev/null; done
free -h; swapon --show; nproc; df -h / /mnt
