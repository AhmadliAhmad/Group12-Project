#!/bin/sh
# Starts Alertmanager with Telegram notifications when the bot token and chat id are set.
set -e
if [ -n "$TELEGRAM_BOT_TOKEN" ] && [ -n "$TELEGRAM_CHAT_ID" ]; then
  umask 077
  printf '%s' "$TELEGRAM_BOT_TOKEN" > /tmp/telegram_bot_token
  sed -e "s|__TELEGRAM_CHAT_ID__|$TELEGRAM_CHAT_ID|" \
      -e "s|__TELEGRAM_API_URL__|${TELEGRAM_API_URL:-https://api.telegram.org}|" \
      /etc/alertmanager/alertmanager.yml.tmpl > /tmp/alertmanager.yml
  echo "Alertmanager: Telegram notifications on (chat $TELEGRAM_CHAT_ID)."
else
  cp /etc/alertmanager/alertmanager-no-telegram.yml /tmp/alertmanager.yml
  echo "Alertmanager: TELEGRAM_BOT_TOKEN / TELEGRAM_CHAT_ID not set, alerts are shown but not sent."
fi
exec /bin/alertmanager --config.file=/tmp/alertmanager.yml --storage.path=/alertmanager
