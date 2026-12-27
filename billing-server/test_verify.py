import unittest
from verify import eligible


class EligibilityTests(unittest.TestCase):
    def test_purchased_only(self):
        self.assertTrue(eligible({"purchaseState": 0, "productId": "a"}, "a"))
        self.assertFalse(eligible({"purchaseState": 2}, "a"))
        self.assertFalse(eligible({"purchaseState": 0, "productId": "b"}, "a"))
        self.assertFalse(eligible({"purchaseState": 0, "consumptionState": 1}, "a"))

    def test_test_purchases_are_opt_in(self):
        purchase = {"purchaseState": 0, "purchaseType": 0}
        self.assertFalse(eligible(purchase, "a"))
        self.assertTrue(eligible(purchase, "a", allow_test=True))


if __name__ == "__main__":
    unittest.main()
