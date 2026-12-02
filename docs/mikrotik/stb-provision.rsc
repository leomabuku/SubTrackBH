# SubTrack BH — provision a new hotspot account
#
# Run this once when a subscriber signs up, BEFORE the first sync. The sync
# script only flips disabled=yes/no on accounts that already exist; it never
# creates them, so a brand-new subscriber needs an account here first.
#
# Username = the subscriber's phone in local form (07XXXXXXXX), matching
# hotspotUsername() in web/src/lib/services/router-sync.ts.

:global stbNewName "0768849651"
:global stbNewPassword "change-me-please"
:global stbNewComment "STB: Leo demo"

:if ([:len [/ip hotspot user find name=$stbNewName]] = 0) do={
  /ip hotspot user
  add name=$stbNewName password=$stbNewPassword \
      profile=stb-unlimited \
      comment=$stbNewComment \
      disabled=no
  :log info ("SubTrack BH: created hotspot user " . $stbNewName)
} else={
  /ip hotspot user set [find name=$stbNewName] comment=$stbNewComment
  :log info ("SubTrack BH: hotspot user " . $stbNewName . " already existed — comment refreshed")
}

# Optional: force the first login through the hotspot page rather than a
# cookie-based bypass, and set a MAC limit consistent with shared-users=3.
# :foreach m in={""} do={ }