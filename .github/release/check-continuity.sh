#!/usr/bin/env bash
# Signing-identity and version continuity against the most recent published release:
#  - its APK must be signed by the SAME certificate as the key restored for this release
#  - the new versionCode must be higher than that APK's real versionCode
#  - its published checksum is compared with its APK (a mismatch, missing or unreadable checksum warns)
#  - a published release with NO APK asset is skipped (older ones are tried); if none has an APK, the declared
#    BASELINE_CERT_SHA256 (required) and ACCEPT_SIGNER_CHANGE_TO decide. API/auth/download failures always stop the run.
#  - APKs distributed OUTSIDE GitHub Releases (e.g. sent to friends) are covered by BASELINE_CERT_SHA256
# Env: REPO, TAG, CERT, NEW_CODE, BT (build-tools dir with apksigner + aapt2), GH_TOKEN,
#      BASELINE_CERT_SHA256 (variable: 64-hex signer of already-distributed APKs, or the word "none"),
#      ACCEPT_SIGNER_CHANGE_TO (optional, explicit approval of an identity change)
set -euo pipefail
. "$(dirname "$0")/lib.sh"
need gh; need jq
REPO="${REPO:?}"; TAG="${TAG:?}"; CERT="$(norm_hex "${CERT:?}")"; NEW_CODE="${NEW_CODE:?}"; BT="${BT:?}"
[ -x "$BT/apksigner" ] && [ -x "$BT/aapt2" ] || err "Build tools missing" "apksigner/aapt2 were not found in $BT."

tmp="$(mktemp -d)"; trap 'rm -rf "$tmp"' EXIT
# --- Baseline: the signer of APKs that were handed out before (or outside) GitHub Releases ------------------------
BASE="$(printf '%s' "${BASELINE_CERT_SHA256:-}" | tr -d ' \r\n')"
BASE_LC="$(printf '%s' "$BASE" | tr 'A-Z' 'a-z')"
BASELINE_KNOWN=0
if [ "$BASE_LC" = none ]; then
  note "Baseline: you declared that no APK signed with any other key was ever distributed."
elif [ -n "$BASE" ]; then
  BASE_HEX="$(norm_hex "$BASE")"
  is_sha256 "$BASE_HEX" || err "BASELINE_CERT_SHA256 is malformed" "The repository variable BASELINE_CERT_SHA256 must be a 64-digit SHA-256 fingerprint or the word none."
  BASELINE_KNOWN=1
  if [ "$BASE_HEX" != "$CERT" ]; then
    if [ -n "${ACCEPT_SIGNER_CHANGE_TO:-}" ] && [ "$(norm_hex "$ACCEPT_SIGNER_CHANGE_TO")" = "$CERT" ]; then
      warn "Signing identity change accepted" "APKs already distributed are signed by $BASE_HEX; this release uses $CERT because ACCEPT_SIGNER_CHANGE_TO says so. Everyone with the old app must back up, uninstall and reinstall (RELEASING.md > Recovery)."
    else
      err "Signing key differs from the distributed APK" "APKs already in people's hands are signed by $BASE_HEX but the key restored for this release is $CERT. Those phones would REFUSE this update. Restore the original key, or, if you really accept a one-time reinstall for everyone, set the repository variable ACCEPT_SIGNER_CHANGE_TO to $CERT (RELEASING.md > Signing identity)."
    fi
  else
    note "Baseline: same certificate as the APKs already distributed."
  fi
fi

# Classify a failed gh call from its stderr, so an outage or a bad token is never mistaken for "nothing there".
gh_kind() {
  if   grep -Eqi 'HTTP 401|HTTP 403|bad credentials|requires authentication|authentication|must be authenticated|auth token|saml|forbidden' <<<"$1"; then echo "authentication/permission failure"
  elif grep -Eqi 'rate limit' <<<"$1"; then echo "API rate limit"
  elif grep -Eqi 'HTTP 404|release not found|not found' <<<"$1"; then echo "release not found"
  elif grep -Eqi 'HTTP 5[0-9][0-9]|timeout|timed out|connection|network|could not resolve|unreachable|EOF' <<<"$1"; then echo "GitHub/network failure"
  else echo "unclassified gh failure"; fi
}

lerr="$tmp/list.err"
LIST="$(gh release list --repo "$REPO" --limit 50 --json tagName,isDraft,isPrerelease 2>"$lerr")" \
  || err "Couldn't list releases" "gh release list failed for $REPO ($(gh_kind "$(cat "$lerr")")). Re-run the workflow."

# Published (non-draft, non-prerelease) releases with a clean X.Y.Z tag, newest version first.
cands=()
while IFS= read -r t; do
  [ -n "$t" ] && [ "$t" != "$TAG" ] || continue
  c="$(version_code "$t" 2>/dev/null)" || continue
  cands+=("$c $t")
done < <(jq -r '.[] | select((.isDraft|not) and (.isPrerelease|not)) | .tagName' <<<"$LIST" | tr -d '\r')
sorted=()
if [ "${#cands[@]}" -gt 0 ]; then mapfile -t sorted < <(printf '%s\n' "${cands[@]}" | sort -rn); fi

# Find the newest release that really carries an APK. A release that exists but has NO APK asset (for example a
# tag-only or notes-only historical release) is not a verifiable APK release: it is reported and skipped. A failure to
# READ a release (API, authentication, network) is never treated as "no APK": it stops the run.
best=""; best_code=0; skipped=()
for row in "${sorted[@]}"; do
  t="${row#* }"; c="${row%% *}"
  verr="$tmp/view.err"
  if ! VIEW="$(gh release view "$t" --repo "$REPO" --json assets 2>"$verr")"; then
    err "Couldn't read the previous release" "gh release view $t failed ($(gh_kind "$(cat "$verr")")): $(head -c 200 "$verr" | tr '\n' ' '). This is NOT treated as 'no APK'. Fix access or re-run; nothing was built."
  fi
  jq -e '.assets | type == "array"' >/dev/null 2>&1 <<<"$VIEW" \
    || err "Couldn't read the previous release" "gh release view $t returned an unreadable asset list. This is NOT treated as 'no APK'. Re-run the workflow."
  n="$(jq '[.assets[].name | select(test("\\.apk$"; "i"))] | length' <<<"$VIEW" | tr -d '\r')"
  if [ "$n" -gt 0 ]; then best="$t"; best_code="$c"; break; fi
  skipped+=("$t")
  warn "Previous release has no APK" "Release $t is published but has no .apk asset, so it cannot be compared; looking at the next older release."
done

if [ -z "$best" ]; then
  if [ -z "$BASE" ]; then
    err "Signing continuity is unresolved" "There is no earlier GitHub release with an APK to compare with${skipped:+ (published releases without an APK: ${skipped[*]})}, and the repository variable BASELINE_CERT_SHA256 is not set, so nothing proves this key matches the APKs people already have. Set BASELINE_CERT_SHA256 to the signer fingerprint of the APK you distributed, or to the word none if no APK signed with another key was ever given to anyone (RELEASING.md > Signing identity). Nothing was built."
  fi
  if [ "${#skipped[@]}" -gt 0 ]; then
    note "No earlier published release has an APK (${skipped[*]} exist without one); continuity rests on the declared BASELINE_CERT_SHA256 and ACCEPT_SIGNER_CHANGE_TO. The new APK is still fully verified by verify-apk.sh."
  else
    note "No earlier published release to compare with; continuity rests on BASELINE_CERT_SHA256."
  fi
  out previous_apk_code ""; exit 0
fi

derr="$tmp/dl.err"
gh release download "$best" --repo "$REPO" --dir "$tmp" --pattern '*.apk' --pattern '*.sha256' >/dev/null 2>"$derr" \
  || err "Couldn't download the previous release" "Release $best lists an APK but downloading it failed ($(gh_kind "$(cat "$derr")")). This is NOT treated as 'no APK'. Re-run the workflow."
shopt -s nullglob; apks=("$tmp"/*.apk)
[ "${#apks[@]}" -eq 1 ] || err "Previous release is unusual" "Release $best has ${#apks[@]} APK files after download; expected exactly one."
PREV="${apks[0]}"

if sums=("$tmp"/*.sha256) && [ "${#sums[@]}" -ge 1 ]; then
  want="$(cut -d' ' -f1 "${sums[0]}" | head -n1 | tr 'A-F' 'a-f' | tr -d '\r')"; have="$(sha256sum "$PREV" | cut -d' ' -f1)"
  if ! is_sha256 "$want"; then
    warn "Previous release checksum is unreadable" "The .sha256 published with $best does not contain a 64-digit SHA-256. The signature and version checks below still apply."
  elif [ "$want" != "$have" ]; then
    warn "Previous release checksum is wrong" "The .sha256 published with $best does not match its APK. Phones updating from an older version to $best are being refused; consider re-publishing it."
  fi
else
  warn "Previous release has no checksum" "$best has no .sha256 file."
fi

PREV_CERT="$("$BT/apksigner" verify --print-certs "$PREV" 2>/dev/null | sed -n 's/^Signer #1 certificate SHA-256 digest: //p' | head -n1 | tr 'A-F' 'a-f')" || true
[ -n "$PREV_CERT" ] || err "Previous release not verifiable" "apksigner could not read the signature of $best."
if [ "$PREV_CERT" != "$CERT" ]; then
  if [ -n "${ACCEPT_SIGNER_CHANGE_TO:-}" ] && [ "$(norm_hex "$ACCEPT_SIGNER_CHANGE_TO")" = "$CERT" ]; then
    warn "Signing identity change accepted" "Release $best was signed by $PREV_CERT; this release uses $CERT because ACCEPT_SIGNER_CHANGE_TO says so. Existing installs must be reinstalled (RELEASING.md > Recovery)."
  else
    err "Signing key changed" "The previous release $best is signed by certificate $PREV_CERT but the key restored for this release is $CERT. Phones with $best installed would REFUSE this update. Restore your original key into the KEYSTORE_BASE64 secret. If you really intend to change identity, set the repository variable ACCEPT_SIGNER_CHANGE_TO to $CERT (RELEASING.md > Recovery)."
  fi
else
  note "Signing identity continues: same certificate as $best."
fi

PREV_PKG="$("$BT/aapt2" dump badging "$PREV" 2>/dev/null | grep -m1 '^package:' || true)"
PREV_VC="$(printf '%s' "$PREV_PKG" | sed -n "s/.* versionCode='\([^']*\)'.*/\1/p")"
[ -n "$PREV_VC" ] || err "Previous release not readable" "aapt2 could not read the version of $best."
(( NEW_CODE > PREV_VC )) || err "versionCode not increasing" "This release's versionCode $NEW_CODE is not higher than $best's real versionCode $PREV_VC. Android refuses such an update. Use a higher version."
note "Version continues: $NEW_CODE > $PREV_VC ($best)."
out previous_apk_code "$PREV_VC"
