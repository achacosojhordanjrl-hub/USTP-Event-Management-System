IMAGE / LOGO RESOURCE FIX

This update keeps the original images in src/images and loads them through the classpath,
so they appear both when running from NetBeans and when running the packaged JAR.

What was fixed:
- Added forms.ImageAssets to resolve image paths from src/images, images/, and the JAR classpath.
- Updated event poster loading to search /images resources reliably.
- Updated USTP logo loaders to use the original supplied logo assets from /images.
- Student dashboard banner now falls back to the existing supplied dashboard/background artwork.
- Kept the QR scan result's student profile photo sourced from Student.profile_picture in MySQL.

If a student has not uploaded a profile picture, the original placeholder remains visible.
If a posted event has no uploaded poster, the existing event-card placeholder remains visible.
No database migration is required for this image-path fix.
