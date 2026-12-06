# AI Snap Quests

AI Snap verifies real-life habit completion using a photo captured directly in AmniQuest.

## Privacy & Verification Engines

- **Local On-Device AI (Default)**: Runs SigLIP 2 (ONNX Runtime Mobile) locally on your device. Recommended model: **FP16 High-Precision (~715 MB)** for the best multi-object and complex-angle accuracy. Zero photos leave your phone.
- **Personal Gemini API Key (Optional)**: Bring your own Google Gemini API key in Settings. Photos are sent directly from your device to Google's Gemini API using your personal key.

## Tips for Best Accuracy

- Write a clear, specific task description (for example, "A clean, made bed with pillows arranged").
- Add 1-3 concrete visual features to look for.
- Ensure good lighting and frame the subject clearly.
