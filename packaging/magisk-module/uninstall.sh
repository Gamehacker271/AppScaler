#!/system/bin/sh
pm uninstall io.github.gamehacra.appscaler >/dev/null 2>&1 || true
rm -rf /data/system/package_cache/* 2>/dev/null || true
