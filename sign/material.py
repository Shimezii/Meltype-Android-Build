"""Recreate the same Android signing certificate from one private repository secret."""
import base64, os, sys
from datetime import datetime, timezone
from pathlib import Path
from cryptography import x509
from cryptography.hazmat.primitives import hashes, serialization
from cryptography.hazmat.primitives.asymmetric import rsa

os.umask(0o077)
out = Path(sys.argv[1])
key = serialization.load_der_private_key(
    base64.b64decode(os.environ.pop("SUMIRE_SIGNING_KEY").strip(), validate=True), None)
if not isinstance(key, rsa.RSAPrivateKey) or key.key_size < 3072:
    raise ValueError("Expected a Sumire RSA key")
# Never change these fields for this application ID. Android compares certificates.
name = x509.Name([x509.NameAttribute(x509.NameOID.COMMON_NAME, "Sumire Lab")])
cert = (x509.CertificateBuilder().subject_name(name).issuer_name(name)
        .public_key(key.public_key()).serial_number(1)
        .not_valid_before(datetime(2025,1,1,tzinfo=timezone.utc))
        .not_valid_after(datetime(2125,1,1,tzinfo=timezone.utc))
        .sign(key, hashes.SHA256()))
(out/"key.pk8").write_bytes(key.private_bytes(serialization.Encoding.DER,
    serialization.PrivateFormat.PKCS8, serialization.NoEncryption()))
(out/"cert.der").write_bytes(cert.public_bytes(serialization.Encoding.DER))
