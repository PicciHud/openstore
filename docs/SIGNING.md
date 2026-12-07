# Release signing (maintainer only)

The release key already exists. Restore it from your encrypted backup. Generating another key would break the update path for every installed OpenStore.

## Original setup (reference)

1. The maintainer originally created the key in a private directory outside the checkout:

   ```sh
   mkdir -p -m 700 /path/to/private-dir
   keytool -genkeypair -storetype PKCS12 -alias openstore -keyalg RSA -keysize 3072 -validity 10000 \
     -keystore "/path/to/private-dir/openstore.p12"
   ```

2. Keep an encrypted backup of the keystore and store its password in a password manager.
3. Upload the existing keystore as a secret (Linux):

   ```sh
   base64 -w 0 "/path/to/private-dir/openstore.p12" |
     gh secret set KEYSTORE_BASE64 --repo PicciHud/openstore
   ```

4. In GitHub: Settings → Secrets and variables → Actions, set `KEY_ALIAS` = `openstore`, `KEYSTORE_PASSWORD` = store password, `KEY_PASSWORD` = key password (same as the store password for this PKCS12). Treat the Base64 value as private key material.
