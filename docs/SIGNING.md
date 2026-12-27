# Release signing (maintainer only)

The release key already exists. Restore it from your encrypted backup. Generating another key would break the update path for every installed OpenStore.

Before publication, CI verifies the signed APK with Android Build Tools and requires exactly one signer with the historical OpenStore certificate. Its public SHA-256 fingerprint is `441ce33e1bc82b42206a2e2cb0653fe2e10675e0f9597c65badfbca99a27d7f6`. This matches the certificate on release `v0.7.8-openstore.2` and the F-Droid recipe's `AllowedAPKSigningKeys`. If this check fails after restoring the signing secrets, verify the keystore and alias against the original backup.

The [public fingerprint](../README.md#check-the-signing-certificate) is a digest of the certificate distributed with the APK. It can be shared without exposing the private key. Keep the keystore and its passwords private. See [Android app signing](https://developer.android.com/studio/publish/app-signing).

## Release checksums

After signature verification, the workflow calculates SHA-256 over the signed APK and appends the checksum, asset name and [verification instructions](../README.md#verify-the-download) to the GitHub release notes. Tag builds, manual releases and resumed drafts use the same notes file. The tracked changelog links to the instructions and stays under manual version control.

## Original setup (reference)

1. The maintainer originally created the key in a private directory outside the checkout:

   ```sh
   mkdir -p -m 700 /path/to/private-dir
   keytool -genkeypair -storetype PKCS12 -alias openstore -keyalg RSA -keysize 3072 -validity 10000 \
     -keystore "/path/to/private-dir/openstore.p12"
   ```

2. Keep an encrypted backup of the keystore and store its password in a password manager.
3. Upload the existing keystore as the secret `KEYSTORE_BASE64` (no GitHub CLI is installed). Print it as one Base64 line, copy it, then paste it into the secret in GitHub:

   ```sh
   base64 -w 0 "/path/to/private-dir/openstore.p12"; echo
   ```

4. In GitHub: Settings → Secrets and variables → Actions → New repository secret, set `KEYSTORE_BASE64` to the copied value, `KEY_ALIAS` = `openstore`, `KEYSTORE_PASSWORD` = store password, `KEY_PASSWORD` = key password (same as the store password for this PKCS12). Treat the Base64 value as private key material and clear the terminal afterwards.
