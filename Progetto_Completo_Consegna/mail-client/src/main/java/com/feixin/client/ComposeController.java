package com.feixin.client;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.w3c.dom.Document;
import org.w3c.dom.Element;

import com.feixin.client.MailClientService.MailResult;

import it.azienda.mail.common.Allegato;
import it.azienda.mail.common.XMLHelper;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuButton;
import javafx.scene.control.MenuItem;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.paint.Color;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

public class ComposeController {

    private static final long MAX_TOTAL_BYTES = 20L * 1024 * 1024; // 20 MB

    @FXML private TextField recipientField;
    @FXML private TextField subjectField;
    @FXML private TextArea bodyArea;
    @FXML private Label feedbackLabel;

    @FXML private MenuButton draftsMenuButton;

    @FXML private Button attachButton;
    @FXML private Label attachmentInfoLabel;
    @FXML private Button removeAttachmentButton;
    @FXML private Button deleteDraftButton;
    @FXML private Button sendButton;

    private final MailClientService mailService = new MailClientService();
    private final List<Allegato> selectedAttachments = new ArrayList<>();
    private Path loadedDraftFile = null;
    private boolean sending = false;

    @FXML
    public void initialize() {
        String prefillRecipient = SessionContext.consumeReplyRecipient();
        String prefillSubject = SessionContext.consumeReplySubject();
        if (!prefillRecipient.isEmpty()) {
            recipientField.setText(prefillRecipient);
        }
        if (!prefillSubject.isEmpty()) {
            subjectField.setText(prefillSubject);
        }

        refreshDraftsMenu();
    }

    @FXML
    private void handleAttachFile() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Seleziona uno o più file da allegare");
        List<File> files = chooser.showOpenMultipleDialog(recipientField.getScene().getWindow());
        if (files == null || files.isEmpty()) return;

        long currentTotal = selectedAttachments.stream().mapToLong(Allegato::getDimensioneByte).sum();

        for (File file : files) {
            if (!file.isFile()) continue;
            long size = file.length();
            if (currentTotal + size > MAX_TOTAL_BYTES) {
                feedbackLabel.setTextFill(Color.web("#DC2626"));
                feedbackLabel.setText("Limite massimo allegati superato (max 20 MB totali).");
                break;
            }
            try {
                byte[] rawBytes = Files.readAllBytes(file.toPath());
                String mimeType = Files.probeContentType(file.toPath());
                if (mimeType == null || mimeType.isBlank()) {
                    mimeType = "application/octet-stream";
                }

                Allegato allegato = new Allegato();
                allegato.setNomeFile(file.getName());
                allegato.setMimeType(mimeType);
                allegato.setDimensioneByte(size);
                allegato.setContenutoBase64(Base64.getEncoder().encodeToString(rawBytes));

                selectedAttachments.add(allegato);
                currentTotal += size;
                feedbackLabel.setText("");
            } catch (Exception ex) {
                feedbackLabel.setTextFill(Color.web("#DC2626"));
                feedbackLabel.setText("Errore lettura file " + file.getName() + ": " + ex.getMessage());
            }
        }
        updateAttachmentUI();
    }

    @FXML
    private void handleRemoveAttachment() {
        selectedAttachments.clear();
        updateAttachmentUI();
    }

    private void updateAttachmentUI() {
        if (selectedAttachments.isEmpty()) {
            attachmentInfoLabel.setText("Nessun file allegato (max 20 MB)");
            removeAttachmentButton.setVisible(false);
            removeAttachmentButton.setManaged(false);
        } else {
            long totalBytes = selectedAttachments.stream().mapToLong(Allegato::getDimensioneByte).sum();
            String names = selectedAttachments.stream()
                    .map(Allegato::getNomeFile)
                    .collect(Collectors.joining(", "));
            attachmentInfoLabel.setText(names + " (" + formatSize(totalBytes) + ")");
            removeAttachmentButton.setVisible(true);
            removeAttachmentButton.setManaged(true);
        }
    }

    @FXML
    private void handleSaveDraft() {
        String recipient = recipientField.getText().trim();
        String subject = subjectField.getText().trim();
        String body = bodyArea.getText();

        if (recipient.isEmpty() && subject.isEmpty() && body.isBlank()) {
            feedbackLabel.setTextFill(Color.web("#DC2626"));
            feedbackLabel.setText("Scrivi almeno un campo prima di salvare la bozza.");
            return;
        }

        try {
            Path draftsDir = getDraftsDirectory();
            Files.createDirectories(draftsDir);

            String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
            Path targetFile = (loadedDraftFile != null && Files.exists(loadedDraftFile))
                    ? loadedDraftFile
                    : draftsDir.resolve("bozza_" + timestamp + ".xml");

            Document doc = XMLHelper.newDocument();
            Element root = doc.createElement("bozza");
            root.setAttribute("salvataIl", LocalDateTime.now().toString());
            doc.appendChild(root);

            XMLHelper.appendTextElement(doc, root, "destinatario", recipient);
            XMLHelper.appendTextElement(doc, root, "oggetto", subject);
            XMLHelper.appendTextElement(doc, root, "corpo", body);

            Files.writeString(targetFile, XMLHelper.documentToSingleLineString(doc), StandardCharsets.UTF_8);
            loadedDraftFile = targetFile;
            setDeleteDraftVisible(true);

            refreshDraftsMenu();
            feedbackLabel.setTextFill(Color.web("#059669"));
            feedbackLabel.setText("Bozza XML salvata in locale (" + targetFile.getFileName() + ").");
        } catch (Exception ex) {
            feedbackLabel.setTextFill(Color.web("#DC2626"));
            feedbackLabel.setText("Errore salvataggio bozza: " + ex.getMessage());
        }
    }

    @FXML
    private void handleDeleteDraft() {
        if (loadedDraftFile == null) return;
        deleteDraftFile(loadedDraftFile);
    }

    private void deleteDraftFile(Path file) {
        try {
            Files.deleteIfExists(file);
            if (file.equals(loadedDraftFile)) {
                loadedDraftFile = null;
                setDeleteDraftVisible(false);
                recipientField.clear();
                subjectField.clear();
                bodyArea.clear();
            }
            refreshDraftsMenu();
            feedbackLabel.setTextFill(Color.web("#059669"));
            feedbackLabel.setText("Bozza eliminata.");
        } catch (Exception ex) {
            feedbackLabel.setTextFill(Color.web("#DC2626"));
            feedbackLabel.setText("Errore eliminazione bozza: " + ex.getMessage());
        }
    }

    private void setDeleteDraftVisible(boolean visible) {
        deleteDraftButton.setVisible(visible);
        deleteDraftButton.setManaged(visible);
    }

    private void refreshDraftsMenu() {
        draftsMenuButton.getItems().clear();
        Path draftsDir = getDraftsDirectory();
        if (!Files.isDirectory(draftsDir)) {
            draftsMenuButton.setText("📂 Bozze (0)");
            MenuItem empty = new MenuItem("Nessuna bozza salvata");
            empty.setDisable(true);
            draftsMenuButton.getItems().add(empty);
            return;
        }

        try (Stream<Path> stream = Files.list(draftsDir)) {
            List<Path> files = stream
                    .filter(p -> p.toString().endsWith(".xml"))
                    .sorted(Comparator.comparing(Path::getFileName).reversed())
                    .toList();

            draftsMenuButton.setText("📂 Bozze (" + files.size() + ")");
            if (files.isEmpty()) {
                MenuItem empty = new MenuItem("Nessuna bozza salvata");
                empty.setDisable(true);
                draftsMenuButton.getItems().add(empty);
                return;
            }

            for (Path file : files) {
                String label = extractDraftTitle(file);
                Menu draftMenu = new Menu(label);

                MenuItem openItem = new MenuItem("Apri bozza");
                openItem.setOnAction(e -> loadDraftFromFile(file));

                MenuItem deleteItem = new MenuItem("Elimina bozza");
                deleteItem.setOnAction(e -> deleteDraftFile(file));

                draftMenu.getItems().addAll(openItem, deleteItem);
                draftsMenuButton.getItems().add(draftMenu);
            }
        } catch (Exception ignored) {
            draftsMenuButton.setText("📂 Bozze (0)");
        }
    }

    private String extractDraftTitle(Path file) {
        try {
            String xml = Files.readString(file, StandardCharsets.UTF_8);
            Document doc = XMLHelper.parseSecure(xml);
            Element root = doc.getDocumentElement();
            String subj = XMLHelper.getTagText(root, "oggetto");
            String dest = XMLHelper.getTagText(root, "destinatario");
            String title = subj.isBlank() ? "(Senza oggetto)" : subj;
            return dest.isBlank() ? title : title + " → " + dest;
        } catch (Exception e) {
            return file.getFileName().toString();
        }
    }

    private void loadDraftFromFile(Path file) {
        try {
            String xml = Files.readString(file, StandardCharsets.UTF_8);
            Document doc = XMLHelper.parseSecure(xml);
            Element root = doc.getDocumentElement();

            recipientField.setText(XMLHelper.getTagText(root, "destinatario"));
            subjectField.setText(XMLHelper.getTagText(root, "oggetto"));
            bodyArea.setText(XMLHelper.getTagText(root, "corpo"));
            loadedDraftFile = file;
            setDeleteDraftVisible(true);

            feedbackLabel.setTextFill(Color.web("#0056D2"));
            feedbackLabel.setText("Bozza caricata: " + file.getFileName());
        } catch (Exception ex) {
            feedbackLabel.setTextFill(Color.web("#DC2626"));
            feedbackLabel.setText("Impossibile leggere la bozza: " + ex.getMessage());
        }
    }

    @FXML
    private void handleSend() {
        if (sending) return;

        String rawRecipient = recipientField.getText().trim().toLowerCase();
        String subject = subjectField.getText().trim();
        String body = bodyArea.getText().trim();

        if (rawRecipient.isEmpty() || subject.isEmpty() || (body.isEmpty() && selectedAttachments.isEmpty())) {
            feedbackLabel.setTextFill(Color.web("#DC2626"));
            feedbackLabel.setText("Compila destinatario, oggetto e testo (oppure allega un file).");
            return;
        }

        String defaultDomain = ClientConfig.get("mail.domain", "azienda.local");
        String recipient = rawRecipient.contains("@") ? rawRecipient : rawRecipient + "@" + defaultDomain;
        String sender = SessionContext.getCurrentUserEmail();
        String token = SessionContext.getAuthToken();

        sending = true;
        sendButton.setDisable(true);
        feedbackLabel.setTextFill(Color.web("#0056D2"));
        feedbackLabel.setText("Invio messaggio in corso...");

        List<Allegato> payloadAttachments = new ArrayList<>(selectedAttachments);

        new Thread(() -> {
            MailResult result = mailService.sendEmail(token, sender, recipient, subject, body, payloadAttachments);
            Platform.runLater(() -> {
                sending = false;
                sendButton.setDisable(false);
                if (result.success()) {
                    if (loadedDraftFile != null) {
                        try {
                            Files.deleteIfExists(loadedDraftFile);
                        } catch (Exception ignored) {}
                    }
                    closeWindow();
                } else {
                    feedbackLabel.setTextFill(Color.web("#DC2626"));
                    feedbackLabel.setText(result.message());
                }
            });
        }).start();
    }

    @FXML
    private void handleCancel() {
        closeWindow();
    }

    private Path getDraftsDirectory() {
        return Paths.get(System.getProperty("user.home"), ".feixin", "drafts");
    }

    private String formatSize(long bytes) {
        if (bytes < 1024) return bytes + " B";
        double kb = bytes / 1024.0;
        if (kb < 1024) return String.format("%.1f KB", kb);
        return String.format("%.2f MB", kb / 1024.0);
    }

    private void closeWindow() {
        Stage stage = (Stage) recipientField.getScene().getWindow();
        stage.close();
    }
}