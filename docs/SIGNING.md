# Release signing (maintainer only)

The release key already exists. Restore it from your encrypted backup. Generating another key would break the update path for every installed OpenStore.

Before publication, CI verifies the signed APK with Android Build Tools and requires exactly one signer with the historical OpenStore certificate. Its public SHA-256 fingerprint is `441ce33e1bc82b42206a2e2cb0653fe2e10675e0f9597c65badfbca99a27d7f6`. This matches the certificate on release `v0.7.8-openstore.2` and the F-Droid recipe's `AllowedAPKSigningKeys`. If this check fails after restoring the signing secrets, verify the keystore and alias against the original backup.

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
