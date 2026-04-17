import random
from locust import HttpUser, task, between

class FlashSaleUser(HttpUser):
    # Simulate a user thinking for 0.1 to 0.5 seconds between clicks
    wait_time = between(0.1, 0.5)

    @task
    def buy_product(self):
        # Generate a random user ID to simulate different customers
        user_id = f"user_{random.randint(1, 10000)}"

        payload = {
            "productId": 1,
            "userId": user_id
        }

        # We target your Spring Boot API
        with self.client.post("/api/v1/buy", json=payload, catch_response=True) as response:
            if response.status_code == 202:
                response.success()
            elif response.status_code == 429:
                response.failure("Rate limited / Sold out")