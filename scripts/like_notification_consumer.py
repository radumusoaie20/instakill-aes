#!/usr/bin/env python3
"""Independent RabbitMQ consumer that forwards LikeCreatedEvent messages to ntfy.sh."""

import argparse
import json
import logging
import os
import signal
import sys
import urllib.error
import urllib.request
from typing import Any

import pika

logging.basicConfig(
    level=os.getenv("LOG_LEVEL", "INFO").upper(),
    format="%(asctime)s [%(levelname)s] %(message)s",
)
logger = logging.getLogger("like-notification-consumer")


def build_notification_message(payload: dict[str, Any]) -> str:
    """Format a human-readable notification body from a LikeCreatedEvent payload."""
    post_id = payload.get("postId", "unknown")
    user_id = payload.get("userId", "unknown")
    occurred_at = payload.get("occurredAt")

    if occurred_at:
        return f"User {user_id} liked post {post_id} at {occurred_at}"
    return f"User {user_id} liked post {post_id}"


def send_ntfy_notification(ntfy_url: str, topic: str, payload: dict[str, Any], timeout: float = 10.0) -> None:
    """Send a plain-text push notification to ntfy.sh for a like event."""
    target_url = f"{ntfy_url.rstrip('/')}/{topic.lstrip('/')}"
    body = build_notification_message(payload).encode("utf-8")

    request = urllib.request.Request(
        target_url,
        data=body,
        method="POST",
        headers={
            "Title": "New Like on Instakill",
            "Tags": "heart",
            "Content-Type": "text/plain; charset=utf-8",
        },
    )

    with urllib.request.urlopen(request, timeout=timeout) as response:
        logger.info(
            "Sent ntfy notification to %s (status=%s) for post=%s user=%s",
            target_url,
            response.status,
            payload.get("postId"),
            payload.get("userId"),
        )


def handle_message(
    channel: pika.adapters.blocking_connection.BlockingChannel,
    method: pika.spec.Basic.Deliver,
    _properties: pika.spec.BasicProperties,
    body: bytes,
    ntfy_url: str,
    ntfy_topic: str,
) -> None:
    """Process one RabbitMQ delivery and acknowledge it without crashing on errors."""
    try:
        decoded = body.decode("utf-8")
        payload = json.loads(decoded)
        if not isinstance(payload, dict) or "postId" not in payload or "userId" not in payload:
            logger.warning("Ignoring invalid LikeCreatedEvent payload: %s", decoded)
            return

        logger.info("Received LikeCreatedEvent: %s", decoded)
        send_ntfy_notification(ntfy_url, ntfy_topic, payload)
    except (UnicodeDecodeError, json.JSONDecodeError) as exc:
        logger.error("Failed to decode message body as JSON: %s", exc)
    except urllib.error.URLError as exc:
        logger.error("Failed to deliver notification to ntfy.sh: %s", exc)
    except Exception:
        logger.exception("Unexpected error while handling LikeCreatedEvent")
    finally:
        if channel.is_open:
            channel.basic_ack(delivery_tag=method.delivery_tag)


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser(description="Consume LikeCreatedEvent messages from RabbitMQ and notify via ntfy.sh")
    parser.add_argument("--host", default=os.getenv("RABBITMQ_HOST", "localhost"), help="RabbitMQ host")
    parser.add_argument("--port", type=int, default=int(os.getenv("RABBITMQ_PORT", "5672")), help="RabbitMQ AMQP port")
    parser.add_argument("--username", default=os.getenv("RABBITMQ_USER", "guest"), help="RabbitMQ username")
    parser.add_argument("--password", default=os.getenv("RABBITMQ_PASS", "guest"), help="RabbitMQ password")
    parser.add_argument("--vhost", default=os.getenv("RABBITMQ_VHOST", "/"), help="RabbitMQ virtual host")
    parser.add_argument("--queue", default=os.getenv("RABBITMQ_QUEUE", "like_events"), help="RabbitMQ queue name")
    parser.add_argument("--ntfy-url", default=os.getenv("NTFY_URL", "https://ntfy.sh"), help="Base ntfy server URL")
    parser.add_argument(
        "--ntfy-topic",
        default=os.getenv("NTFY_TOPIC", "instakill-cool-likes"),
        help="ntfy topic name",
    )
    return parser.parse_args()


def main() -> int:
    args = parse_args()
    credentials = pika.PlainCredentials(args.username, args.password)
    parameters = pika.ConnectionParameters(
        host=args.host,
        port=args.port,
        virtual_host=args.vhost,
        credentials=credentials,
    )

    logger.info(
        "Connecting to RabbitMQ at %s:%s (vhost=%s, queue=%s)...",
        args.host,
        args.port,
        args.vhost,
        args.queue,
    )
    connection = pika.BlockingConnection(parameters)
    channel = connection.channel()
    channel.queue_declare(queue=args.queue, durable=True)
    channel.basic_qos(prefetch_count=1)

    def stop_consuming(_signum: int, _frame: Any) -> None:
        logger.info("Shutdown signal received, stopping consumer...")
        if channel.is_open:
            channel.stop_consuming()

    signal.signal(signal.SIGINT, stop_consuming)
    signal.signal(signal.SIGTERM, stop_consuming)

    channel.basic_consume(
        queue=args.queue,
        on_message_callback=lambda ch, method, props, body: handle_message(
            ch, method, props, body, args.ntfy_url, args.ntfy_topic
        ),
    )

    logger.info("Listening for LikeCreatedEvent messages on queue '%s' (ntfy topic '%s')...", args.queue, args.ntfy_topic)
    try:
        channel.start_consuming()
    except KeyboardInterrupt:
        logger.info("Interrupted by user, closing connection...")
    finally:
        if connection.is_open:
            connection.close()

    return 0


if __name__ == "__main__":
    sys.exit(main())
