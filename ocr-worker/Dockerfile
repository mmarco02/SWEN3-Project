FROM eclipse-temurin:25-jdk
# native Tesseract library + German and English language files, used by Tess4J
RUN apt-get update \
    && apt-get install -y --no-install-recommends tesseract-ocr tesseract-ocr-deu tesseract-ocr-eng \
    && rm -rf /var/lib/apt/lists/*
WORKDIR /app
COPY . .
RUN ./mvnw package -DskipTests
# Tess4J loads the native library via JNA, Java 25 warns about that unless native access is allowed
CMD ["java", "--enable-native-access=ALL-UNNAMED", "-jar", "target/ocr-worker-0.0.1-SNAPSHOT.jar"]
