import importlib.util
import io
import json
import unittest
from contextlib import redirect_stdout
from unittest.mock import patch

spec = importlib.util.spec_from_file_location('csc_vault_direct', __file__.replace('test_csc_vault_direct.py', 'csc-vault-direct.py'))
client = importlib.util.module_from_spec(spec)
spec.loader.exec_module(client)


class VaultClientTest(unittest.TestCase):
    def test_login_and_read(self):
        calls = []

        def request(path, context, payload=None, token=None):
            calls.append((path, payload, token))
            if path.endswith('/login'):
                return {'auth': {'client_token': 'temporary'}}
            return {'data': {'data': {'cf': 'test-cf', 'mr': 'test-mr'}}}

        with patch.object(client.AUTH_FILE.__class__, 'read_text', return_value='{"role_id":"r","secret_id":"s"}'), \
             patch.object(client.ssl, 'create_default_context', return_value=object()), \
             patch.object(client, 'request', side_effect=request), redirect_stdout(io.StringIO()) as output:
            client.main()
        self.assertEqual(json.loads(output.getvalue()), {'cf': 'test-cf', 'mr': 'test-mr'})
        self.assertEqual(calls[0], ('/v1/auth/approle/login', {'role_id': 'r', 'secret_id': 's'}, None))
        self.assertEqual(calls[1][2], 'temporary')

    def test_invalid_identity_fails_before_network(self):
        with patch.object(client.AUTH_FILE.__class__, 'read_text', return_value='{"role_id":"r"}'), \
             patch.object(client, 'request') as request:
            with self.assertRaises(ValueError):
                client.main()
            request.assert_not_called()


if __name__ == '__main__':
    unittest.main()
