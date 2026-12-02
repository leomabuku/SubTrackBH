# SubTrack BH — optional enforcement hardening
#
# Run stb-sync.rsc first. These are extras; none of them are required for the
# basic "grace over -> internet cut" behaviour.

# ---------------------------------------------------------------
# 1. Orphan sweep
#
# Disables any hotspot account tagged "STB:" that is NOT in the current
# access list. Catches accounts created by hand, or left over from a
# subscriber who was archived, without the server ever having seen them.
#
# WARNING: the server is the source of truth. Anything tagged STB: that is
# not in the roster gets cut. Test on a bench router first.
# ---------------------------------------------------------------
:global stbOrphanSweep do={
  :global stbAllowed
  :global stbCut
  :foreach u in=[/ip hotspot user find] do={
    :local name [/ip hotspot user get $u name]
    :local comment [/ip hotspot user get $u comment]
    :local known false
    :foreach a in=$stbAllowed do={ :if ($a = $name) do={ :set known true } }
    :foreach c in=$stbCut do={ :if ($c = $name) do={ :set known true } }
    :if (!$known) do={
      :if ([:len $comment] > 4) do={
        :if ([:pick $comment 0 4] = "STB:") do={
          /ip hotspot user set $u disabled=yes
          :log warning ("SubTrack BH: cut orphan account " . $name)
        }
      }
    }
  }
}

# ---------------------------------------------------------------
# 2. Duplicate-session kick
#
# One subscriber, one device at a time beyond the profile's shared-users
# limit. Removes the oldest active session when the same username logs in
# twice — the usual "sharing the password" workaround.
# ---------------------------------------------------------------
:global stbKickDuplicates do={
  :foreach s in=[/ip hotspot active find] do={
    :local user [/ip hotspot active get $s user]
    :local count [/ip hotspot active find user=$user]
    :if ([:len $count] > 1) do={
      /ip hotspot active remove $s
      :log warning ("SubTrack BH: kicked duplicate session for " . $user)
    }
  }
}

# ---------------------------------------------------------------
# 3. Package the two functions as scripts and schedule them
# ---------------------------------------------------------------
/system script
add name=stb-orphans policy=read,write,test source={
  :global stbAllowed
  :global stbCut
  :foreach u in=[/ip hotspot user find] do={
    :local name [/ip hotspot user get $u name]
    :local comment [/ip hotspot user get $u comment]
    :local known false
    :foreach a in=$stbAllowed do={ :if ($a = $name) do={ :set known true } }
    :foreach c in=$stbCut do={ :if ($c = $name) do={ :set known true } }
    :if (!$known) do={
      :if ([:len $comment] > 4) do={
        :if ([:pick $comment 0 4] = "STB:") do={
          /ip hotspot user set $u disabled=yes
          :log warning ("SubTrack BH: cut orphan account " . $name)
        }
      }
    }
  }
}

/system script
add name=stb-duplicates policy=read,write,test source={
  :foreach s in=[/ip hotspot active find] do={
    :local user [/ip hotspot active get $s user]
    :local count [/ip hotspot active find user=$user]
    :if ([:len $count] > 1) do={
      /ip hotspot active remove $s
      :log warning ("SubTrack BH: kicked duplicate session for " . $user)
    }
  }
}

# Run the sync first, then sweep — the sweep needs stbAllowed/stbCut in scope,
# which the imported sync script leaves behind.
/system scheduler
add name=stb-enforce interval=1h on-event={ /system script run stb-sync; /system script run stb-orphans } \
    start-time=02:00:00 policy=read,write,test
add name=stb-duplicates-run interval=2m on-event=stb-duplicates \
    start-time=startup policy=read,write,test