package com.example.steg;

import javafx.application.Application;
import javafx.embed.swing.SwingFXUtils;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.*;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

public class MainApp extends Application {

    private final StegService stegService = new StegService();
    private ImageView imageView;
    private TextArea messageArea;
    private Label statusLabel;
    private File currentImageFile;

    @Override
    public void start(Stage stage) {
        stage.setTitle("JavaFX Steganography");

        imageView = new ImageView();
        imageView.setPreserveRatio(true);
        imageView.setFitWidth(520);
        imageView.setFitHeight(380);
        BorderPane imagePane = new BorderPane(imageView);
        imagePane.setPrefSize(540, 400);
        imagePane.setStyle("-fx-background-color: #222; -fx-padding: 10; -fx-border-color: #444; -fx-border-radius: 8; -fx-background-radius: 8;");

        messageArea = new TextArea();
        messageArea.setPromptText("Enter message to hide (UTF-8)");
        messageArea.setWrapText(true);
        messageArea.setPrefRowCount(6);

        Button loadBtn = new Button("Load Image");
        Button encodeBtn = new Button("Encode -> Preview");
        Button saveBtn = new Button("Save Encoded PNG");
        Button decodeBtn = new Button("Decode From Image");

        HBox controlsTop = new HBox(10, loadBtn, encodeBtn, saveBtn, decodeBtn);
        controlsTop.setAlignment(Pos.CENTER_LEFT);

        statusLabel = new Label("Ready");
        statusLabel.setStyle("-fx-text-fill: #0f0;");

        VBox rightBox = new VBox(10, new Label("Message:"), messageArea, statusLabel);
        rightBox.setPrefWidth(360);
        rightBox.setPadding(new Insets(10));

        BorderPane root = new BorderPane();
        root.setTop(controlsTop);
        BorderPane.setMargin(controlsTop, new Insets(10));
        root.setCenter(imagePane);
        root.setRight(rightBox);
        root.setPadding(new Insets(10));

        // Actions
        loadBtn.setOnAction(e -> onLoad(stage));
        encodeBtn.setOnAction(e -> onEncode());
        saveBtn.setOnAction(e -> onSave(stage));
        decodeBtn.setOnAction(e -> onDecode());

        Scene scene = new Scene(root, 980, 520);
        stage.setScene(scene);
        stage.show();
    }

    private void onLoad(Stage stage) {
        FileChooser fc = new FileChooser();
        fc.setTitle("Open Image (PNG recommended)");
        fc.getExtensionFilters().addAll(
                new FileChooser.ExtensionFilter("PNG Images", "*.png"),
                new FileChooser.ExtensionFilter("All Images", "*.png", "*.jpg", "*.jpeg", "*.bmp")
        );
        File file = fc.showOpenDialog(stage);
        if (file != null) {
            try {
                Image img = new Image(file.toURI().toString());
                imageView.setImage(img);
                currentImageFile = file;
                setStatus("Loaded: " + file.getName(), true);
            } catch (Exception ex) {
                setStatus("Failed to load image: " + ex.getMessage(), false);
            }
        }
    }

    private void onEncode() {
        Image img = imageView.getImage();
        if (img == null) {
            setStatus("Load an image first.", false);
            return;
        }
        String msg = messageArea.getText();
        if (msg == null) msg = "";

        try {
            BufferedImage src = SwingFXUtils.fromFXImage(img, null);
            byte[] payload = msg.getBytes(StandardCharsets.UTF_8);
            BufferedImage encoded = stegService.encodeLSB(src, payload);
            WritableImage fxImg = SwingFXUtils.toFXImage(encoded, null);
            imageView.setImage(fxImg);
            setStatus("Message encoded into preview. Use 'Save Encoded PNG' to persist.", true);
        } catch (IllegalArgumentException ex) {
            setStatus("Encode error: " + ex.getMessage(), false);
        }
    }

    private void onSave(Stage stage) {
        Image img = imageView.getImage();
        if (img == null) {
            setStatus("Nothing to save.", false);
            return;
        }
        FileChooser fc = new FileChooser();
        fc.setTitle("Save Encoded Image (PNG Required)");
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("PNG Image", "*.png"));
        fc.setInitialFileName("encoded.png");
        File out = fc.showSaveDialog(stage);
        if (out != null) {
            if (!out.getName().toLowerCase().endsWith(".png")) {
                out = new File(out.getAbsolutePath() + ".png");
            }
            try {
                BufferedImage bi = SwingFXUtils.fromFXImage(img, null);
                ImageIO.write(bi, "png", out);
                setStatus("Saved: " + out.getAbsolutePath(), true);
            } catch (IOException ex) {
                setStatus("Save failed: " + ex.getMessage(), false);
            }
        }
    }

    private void onDecode() {
        Image img = imageView.getImage();
        if (img == null) {
            setStatus("Load an image with hidden message, then click Decode.", false);
            return;
        }
        try {
            BufferedImage bi = SwingFXUtils.fromFXImage(img, null);
            byte[] decoded = stegService.decodeLSB(bi);
            String msg = new String(decoded, StandardCharsets.UTF_8);
            messageArea.setText(msg);
            setStatus("Decoded message length: " + decoded.length + " bytes", true);
        } catch (IllegalArgumentException ex) {
            setStatus("Decode error: " + ex.getMessage(), false);
        }
    }

    private void setStatus(String text, boolean ok) {
        statusLabel.setText(text);
        statusLabel.setStyle(ok ? "-fx-text-fill: #0f0;" : "-fx-text-fill: #f55;");
    }

    public static void main(String[] args) {
        launch(args);
    }
}
