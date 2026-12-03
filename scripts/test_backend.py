#!/usr/bin/env python3
"""Exercise the actual REST, gRPC, Kafka and PostgreSQL services through Compose."""

import argparse
import json
import subprocess
import time
from urllib.error import HTTPError
from urllib.request import Request, urlopen
from uuid import uuid4


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--url", default="http://127.0.0.1:8080")
    parser.add_argument("--project", help="Compose project to use for the optional outage test")
    parser.add_argument("--env-file", help="Compose env file for the optional outage test")
    parser.add_argument("--inventory-outage", action="store_true", help="Stop and restore Inventory during the purchase")
    args = parser.parse_args()
    base_url = args.url.rstrip("/")

    def request(method, path, status, body=None):
        data = json.dumps(body).encode() if body is not None else None
        req = Request(base_url + path, data=data, method=method, headers={"Content-Type": "application/json"})
        try:
            response = urlopen(req, timeout=15)
        except HTTPError as error:
            response = error
        with response:
            payload = response.read().decode()
            assert response.code == status, (method, path, response.code, payload)
            assert response.headers.get("Content-Type", "").startswith("application/json") or not payload, payload
            return json.loads(payload) if payload else None, response.headers

    def compose(*command):
        prefix = ["docker", "compose"]
        if args.env_file:
            prefix += ["--env-file", args.env_file]
        if args.project:
            prefix += ["-p", args.project]
        subprocess.run(prefix + list(command), check=True, timeout=90)

    suffix = uuid4().hex[:12]
    owner, _ = request("POST", "/api/v1/users", 201, {"email": f"owner-{suffix}@example.com", "displayName": "Owner"})
    member, _ = request("POST", "/api/v1/users", 201, {"email": f"member-{suffix}@example.com", "displayName": "Member"})
    home, _ = request("POST", "/api/v1/households", 201, {"ownerId": owner["id"], "name": f"Home {suffix}"})
    request("POST", "/api/v1/households/join", 200, {"userId": member["id"], "inviteCode": home["inviteCode"]})
    member_homes, _ = request("GET", f"/api/v1/users/{member['id']}/households", 200)
    assert home in member_homes

    root = f"/api/v1/households/{home['id']}"
    missing = f"/api/v1/households/{uuid4()}"
    error, _ = request("GET", f"{missing}/products", 404)
    assert error["code"] == "NOT_FOUND"
    product, _ = request("POST", f"{root}/products", 201, {
        "name": "Milk", "unit": "MILLILITER", "minimumQuantity": "1000",
    })
    product_id = product["id"]
    low, _ = request("GET", f"{root}/products/low-stock", 200)
    assert any(p["id"] == product_id for p in low)

    shopping = f"{root}/shopping-items"
    error, _ = request("POST", shopping, 404, {"productId": str(uuid4()), "quantity": "1500"})
    assert error["code"] == "NOT_FOUND"
    item_body = {"productId": product_id, "quantity": "1500"}
    item, _ = request("POST", shopping, 201, item_body)
    item_url = f"{shopping}/{item['id']}"
    purchase_url = f"{item_url}/purchase"
    batch_url = f"{root}/products/{product_id}/batches"
    purchase_body = {"storage": "FRIDGE"}
    invalid_dates = {"storage": "FRIDGE", "purchasedOn": "2026-12-03", "expiresOn": "2026-12-02"}
    error, _ = request("POST", purchase_url, 400, invalid_dates)
    assert error["code"] == "INVALID_INPUT"
    error, _ = request("POST", purchase_url, 400, {"storage": "FRIDGE", "expiresOn": "+10000000-01-01"})
    assert error["code"] == "INVALID_INPUT"
    open_item, _ = request("GET", item_url, 200)
    assert open_item["status"] == "OPEN"

    def accept_purchase():
        accepted, headers = request("POST", purchase_url, 202, purchase_body)
        assert headers["Location"] == item_url
        assert accepted["status"] == "PENDING" and accepted["purchaseId"]
        return accepted

    if args.inventory_outage:
        try:
            compose("stop", "inventory")
            error, _ = request("POST", shopping, 503, item_body)
            assert error["code"] == "DEPENDENCY_UNAVAILABLE"
            accepted = accept_purchase()
            duplicate = accept_purchase()
            assert accepted["purchaseId"] == duplicate["purchaseId"]
            still_pending, _ = request("GET", item_url, 200)
            assert still_pending["status"] == "PENDING"
        finally:
            compose("start", "inventory")
    else:
        accepted = accept_purchase()

    deadline = time.monotonic() + 60
    while True:
        current, _ = request("GET", item_url, 200)
        if current["status"] == "PURCHASED":
            break
        assert current["status"] == "PENDING", current
        assert time.monotonic() < deadline, "Purchase stayed pending"
        time.sleep(0.5)

    assert current["purchaseId"] == accepted["purchaseId"]
    error, _ = request("POST", purchase_url, 409, purchase_body)
    assert error["code"] == "CONFLICT"
    batches, _ = request("GET", batch_url, 200)
    assert len(batches) == 1 and batches[0]["id"] == current["batchId"], batches
    assert float(batches[0]["quantity"]) == 1500
    low, _ = request("GET", f"{root}/products/low-stock", 200)
    assert low == [], low
    print("PASS: household membership, gRPC lookups, Kafka purchase, persisted batch and REST errors")
    if args.inventory_outage:
        print("PASS: Inventory outage returns 503, purchase stays pending, recovery applies it once")


if __name__ == "__main__":
    main()
