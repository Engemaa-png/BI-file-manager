# The signing key, kept as a locked copy

`catfe-signing.jks.enc` is the keystore that signs every published build of
Catfe. It is kept encrypted because this repository is public: a plaintext key
here would let anyone sign an update that Android would install over the app.

## What the file is

- AES-256-CBC encryption of `catfe-signing.jks`, written by OpenSSL with a
  random salt, PBKDF2 at 600000 iterations and SHA-256.
- Inside is a PKCS12 keystore with one RSA 4096 key, alias `catfe`, valid until
  April 2054. Its certificate SHA-256 fingerprint is
  `2cafe00271e8929bd063a5506b24bdf5887432feb9e4d7f5e6a772e8a69f337b`.
- Opening it takes two secrets, and neither is in this repository: the
  passphrase for this file, and the keystore password inside it. The owner
  holds both in his password vault.

## How to use it

Decrypt it where the build runs:

```sh
openssl enc -d -aes-256-cbc -pbkdf2 -iter 600000 -md sha256 \
  -in signing/catfe-signing.jks.enc -out catfe-signing.jks -pass file:passphrase.txt
```

Then point `keystore.properties` at the result (see
`keystore.properties.example`), and build:

```sh
./gradlew :app:assembleDebug
/home/sandbox/android-sdk/build-tools/35.0.0/apksigner verify --print-certs \
  app/build/outputs/apk/debug/app-debug.apk
```

The signer must be `CN=Catfe` with the fingerprint above. Any other
fingerprint is a different key, and Android refuses such a build as an update
of the installed app.

To lock a new or changed keystore the same way, run the same command with `-in`
and `-out` swapped.
