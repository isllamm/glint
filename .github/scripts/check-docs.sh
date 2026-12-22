#!/usr/bin/env bash
# Refuses an effect that nobody can find, and a page with a broken picture.
#
# Every public name has to be in llms.txt, which AI coding tools read, and every effect in a page
# under docs/effects. The names come from the `api` listings, which apiCheck keeps in step with the
# code. glint-core is left out, because apps hardly ever use it directly.
set -euo pipefail

problems=0
problem() {
  echo "::error::$1"
  problems=1
}

# Public only because Kotlin libraries cannot share code in any other way. Apps are told to stay away.
internal="$(grep -rhA1 --include='*.kt' '^@InternalGlintApi$' glint-*/src | grep '^public ')"
is_internal() {
  grep -qw -- "$1" <<<"$internal"
}

declaration='(\(androidx\.compose\.ui/Modifier\)\.)?dev\.glint\.compose\.[a-z]+/([A-Za-z]+)[ (].*'

for listing in glint-*/api/*.klib.api; do
  [[ "$listing" == glint-core/* ]] && continue
  effects="$(sed -nE "s#^final fun $declaration#\2#p" "$listing" | sort -u)"
  classes="$(sed -nE "s#^(final|sealed|open|abstract) (enum )?(class|object|interface) $declaration#\5#p" "$listing" | sort -u)"
  for name in $effects $classes; do
    is_internal "$name" && continue
    grep -qw -- "$name" llms.txt || problem "$name is public but not in llms.txt."
  done
  for name in $effects; do
    [[ "$name" == remember* ]] || is_internal "$name" || grep -rqw -- "$name" docs/effects docs/guides || problem "$name has no entry in docs/effects."
  done
done

while read -r picture; do
  [[ -f "$picture" ]] || problem "$picture is shown in the docs but does not exist."
done < <(grep -ohE '(\.\./|docs/)media/[a-z0-9-]+\.[a-z0-9]+' README.md docs/effects/*.md docs/guides/*.md |
  sed -E 's#^(\.\./|docs/)#docs/#' | sort -u)

[[ $problems == 0 ]] && echo "Every effect is documented and every picture exists."
exit $problems
