
require("dotenv").config();

const express = require("express");
const rateLimit = require("express-rate-limit");

const app = express();

app.use(express.json({ limit: "10kb" }));

const limiter = rateLimit({
    windowMs: 60 * 1000,
    max: 15
});

app.use("/tts", limiter);

app.get("/", (req, res) => {
    res.json({
        name: "ANU Backend",
        status: "Online"
    });
});

app.post("/tts", async (req, res) => {

    try {

        const text = req.body.text;

        if (
            typeof text !== "string" ||
            !text.trim() ||
            text.length > 500
        ) {
            return res.status(400).json({
                error: "Invalid text"
            });
        }

        const apiKey = process.env.ELEVENLABS_API_KEY;
        const voiceId = process.env.ELEVENLABS_VOICE_ID;

        if (!apiKey || !voiceId) {
            return res.status(500).json({
                error: "Voice configuration missing"
            });
        }

        const response = await fetch(
            `https://api.elevenlabs.io/v1/text-to-speech/${voiceId}`,
            {
                method: "POST",

                headers: {
                    "xi-api-key": apiKey,
                    "Content-Type": "application/json",
                    "Accept": "audio/mpeg"
                },

                body: JSON.stringify({
                    text: text,
                    model_id: "eleven_multilingual_v2",
                    voice_settings: {
                        stability: 0.50,
                        similarity_boost: 0.75,
                        style: 0.30,
                        use_speaker_boost: true
                    }
                })
            }
        );

        if (!response.ok) {
            return res.status(502).json({
                error: "ElevenLabs service failed"
            });
        }

        const audio = Buffer.from(
            await response.arrayBuffer()
        );

        res.setHeader("Content-Type", "audio/mpeg");
        res.send(audio);

    } catch (error) {

        console.error(error);

        res.status(500).json({
            error: "Internal server error"
        });
    }
});

const PORT = process.env.PORT || 3000;

app.listen(PORT, () => {
    console.log(`ANU Server running on ${PORT}`);
});
