# SubTrack BH — hotspot sync installer
#
# Paste into Winbox -> Files -> New -> "stb-sync-installer" or run in Terminal.
# Replace REPLACE_WITH_ROUTER_SYNC_TOKEN before saving.
#
# What it does:
#   1. fetches the access directive from SubTrack BH
#   2. runs it (the server sends ready-to-run RouterOS commands, so nothing is
#      parsed on the router)
#   3. removes the temp file
#   4. is scheduled every 5 minutes
#
# Failure behaviour: if the fetch fails, the script logs an error and leaves
# the previous access state alone. A dead subscription server never cuts
# everybody off.

:global stbBaseUrl "https://subtrack-bh-web.vercel.app"
:global stbToken "REPLACE_WITH_ROUTER_SYNC_TOKEN"

/tool fetch url=($stbBaseUrl . "/api/router/sync.rsc?token=" . $stbToken) \
          dst-path="stb-sync.rsc" mode=https

:if ([:len [/file find name="stb-sync.rsc"]] > 0) do={
  :local size [/file get stb-sync.rsc size]
  :if ($size > 40) do={
    /import stb-sync.rsc
    :log info ("SubTrack BH sync: imported " . $size . " bytes")
  } else={
    :log error ("SubTrack BH sync: response too small (" . $size . " bytes) — skipping, access unchanged")
  }
  /file remove stb-sync.rsc
} else={
  :log error "SubTrack BH sync: fetch failed — access unchanged"
}