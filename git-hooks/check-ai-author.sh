#!/bin/sh

if [ "${1:-}" = "--author" ]; then
  [ "$#" -eq 2 ] || { echo "Usage: $0 --author IDENTITY" >&2; exit 2; }
  content="Author: $2"
else
  [ "$#" -eq 1 ] || { echo "Usage: $0 MESSAGE_FILE" >&2; exit 2; }
  # Ignore the diff that "git commit -v" appends below the scissors line.
  content=$(sed '/^# -\{24\} >8 -\{24\}$/,$d' "$1") || exit 1
fi

if printf '%s\n' "$content" | grep -Eiq \
  'author(ed-by)?:.*(\b(claude|copilot|cursor|codex|gemini|opencode)\b|\[bot\]|noreply@anthropic\.com)'
then
  echo "ERROR: AI authorship detected."
  echo "Configure a human GitHub account:"
  echo "  git config user.name \"Your Name\""
  echo "  git config user.email \"your-email@example.com\""
  echo "Then create the commit again."
  exit 1
  fi
if printf '%s\n' "$content" | grep -Eiq \
  'author(ed-by)?:.*(noreply@github\.com)'
then
  echo "ERROR:Invalid username."
  echo "Configure a human GitHub account:"
    echo "  git config user.name \"Your Name\""
    echo "  git config user.email \"your-email@example.com\""
    echo "Then create the commit again."
    exit 1
fi
