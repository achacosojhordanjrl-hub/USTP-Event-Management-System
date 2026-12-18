RUNTIME LIBRARIES REQUIRED
=========================
Place the following JAR files in this folder and add them to NetBeans Project > Properties > Libraries:

1. MySQL Connector/J 8.x (required for MySQL database access)
2. ZXing core (required for real QR generation and QR decoding)
3. ZXing javase (required for QR decoding/image helpers)
4. webcam-capture 0.3.12 (required for webcam access)
5. BridJ 0.7.0 (webcam-capture native bridge dependency)
6. SLF4J API compatible with webcam-capture 0.3.12

The original project.properties contains absolute Windows paths to the user's original JAR folder.
If that folder does not exist on this PC, replace those references with the JARs in this folder.
Use one matching ZXing core/javase version pair; do not keep multiple versions on the runtime classpath.
