import hashlib
import hmac
import unittest

from couch_remote_agent import auth


class AuthTest(unittest.TestCase):
    def test_generated_tokens(self):
        for _ in range(50):
            token = auth.generate_token()
            self.assertEqual(len(token), 16)
            self.assertTrue(set(token) <= set(auth.TOKEN_ALPHABET))

    def test_canonical_and_format(self):
        self.assertEqual(auth.canonical_token(" k7qm-2xpd-r4tn w9hb "), "K7QM2XPDR4TNW9HB")
        self.assertEqual(auth.format_token("k7qm2xpdr4tnw9hb"), "K7QM-2XPD-R4TN-W9HB")

    def test_known_mac(self):
        expected = hmac.new(b"K7QM2XPDR4TNW9HB", b"client:0123", hashlib.sha256).hexdigest()
        self.assertEqual(auth.expected_mac("k7qm-2xpd-r4tn-w9hb", "0123"), expected)

    def test_verify(self):
        mac = auth.expected_mac("K7QM2XPDR4TNW9HB", "n")
        self.assertTrue(auth.verify("K7QM2XPDR4TNW9HB", "n", mac))
        for wrong in (mac[:-1], "", "é", "\ud800", auth.expected_mac("K7QM2XPDR4TNW9HC", "n")):
            self.assertFalse(auth.verify("K7QM2XPDR4TNW9HB", "n", wrong))

    def test_nonce(self):
        nonce = auth.new_nonce()
        self.assertRegex(nonce, r"^[0-9a-f]{32}$")
        self.assertNotEqual(nonce, auth.new_nonce())


if __name__ == "__main__":
    unittest.main()
