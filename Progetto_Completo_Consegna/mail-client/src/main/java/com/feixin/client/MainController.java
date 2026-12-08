package com.feixin.client;

import java.io.File;
import java.nio.file.Files;
import java.util.Base64;
import java.util.List;

import com.feixin.client.MailClientService.MailResult;
import com.feixin.client.SessionContext.EmailItem;

import it.azienda.mail.common.Allegato;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.util.Duration;

public class MainController {

    private enum Folder { INBOX, SENT, TRASH }

    @FXML private Label userEmailLabel;
    @FXML private Label folderTitleLabel;
    @FXML private TextField searchField;
    @FXML private ListView<EmailItem> emailListView;

    @FXML private Button inboxNavButton;
    @FXML private Button sentNavButton;
    @FXML private Button trashNavButton;
    @FXML private Button refreshButton;
    @FXML private ProgressIndicator loadingSpinner;

    @FXML private VBox emptyStateBox;
    @FXML private VBox detailContainer;
    @FXML private Label detailSubjectLabel;
    @FXML private Label detailSenderLabel;
    @FXML private Label detailDateLabel;
    @FXML private TextArea detailBodyArea;

    @FXML private Button replyButton;
    @FXML private Button restoreButton;
    @FXML private Button deleteButton;

    @FXML private HBox attachmentsBox;
    @FXML private Label attachmentNameLabel;

    private final MailClientService mailService = new MailClientService();
    private final AuthClientService authService = new AuthClientService();
    private final ObservableList<EmailItem> trashItems = FXCollections.observableArrayList();

    private FilteredList<EmailItem> currentFilteredList;
    private Folder currentFolder = Folder.INBOX;
    private Timeline autoSyncTimeline;

    private static final String NAV_ACTIVE = "-fx-background-color: #E0E7FF; -fx-text-fill: #0056D2; -fx-font-weight: bold; -fx-background-radius: 6; -fx-cursor: hand;";
    private static final String NAV_IDLE   = "-fx-background-color: transparent; -fx-text-fill: #334155; -fx-background-radius: 6; -fx-cursor: hand;";

    @FXML
    public void initialize() {
        userEmailLabel.setText(SessionContext.getCurrentUserEmail());
        setDetailVisible(false);
        setupEmailCellFactory();

        emailListView.getSelectionModel().selectedItemProperty().addListener((obs, oldVal, selected) -> {
            if (selected == null) {
                setDetailVisible(false);
                return;
            }

            setDetailVisible(true);
            detailSubjectLabel.setText(selected.subject());
            detailSenderLabel.setText(currentFolder == Folder.SENT
                    ? "A: " + selected.recipient()
                    : "Da: " + selected.sender());
            detailDateLabel.setText(selected.date());
            detailBodyArea.setText(stripBasicHtml(selected.body()));

            List<Allegato> atts = selected.attachments();
            if (atts != null && !atts.isEmpty()) {
                Allegato first = atts.get(0);
                String extra = atts.size() > 1 ? " (+" + (atts.size() - 1) + " altri)" : "";
                attachmentNameLabel.setText("📎 " + first.getNomeFile() + extra);
                attachmentsBox.setVisible(true);
                attachmentsBox.setManaged(true);
            } else {
                attachmentsBox.setVisible(false);
                attachmentsBox.setManaged(false);
            }

            if (currentFolder == Folder.INBOX && !selected.read() && selected.id() > 0) {
                int index = SessionContext.getInbox().indexOf(selected);
                if (index >= 0) {
                    EmailItem readItem = new EmailItem(
                            selected.id(), selected.sender(), selected.recipient(),
                            selected.subject(), selected.body(), selected.date(),
                            true, selected.attachments()
                    );
                    SessionContext.getInbox().set(index, readItem);
                    emailListView.getSelectionModel().select(readItem);
                    updateUnreadBadge();
                }
                new Thread(() -> mailService.markAsRead(SessionContext.getAuthToken(), selected.id())).start();
            }
        });

        searchField.textProperty().addListener((obs, oldText, query) -> {
            if (currentFilteredList == null) return;
            String q = query == null ? "" : query.trim().toLowerCase();
            currentFilteredList.setPredicate(item -> q.isEmpty()
                    || item.subject().toLowerCase().contains(q)
                    || item.sender().toLowerCase().contains(q)
                    || item.recipient().toLowerCase().contains(q));
        });

        autoSyncTimeline = new Timeline(new KeyFrame(Duration.seconds(20), e -> {
            if (currentFolder != Folder.TRASH) {
                syncCurrentFolder(true);
            }
        }));
        autoSyncTimeline.setCycleCount(Timeline.INDEFINITE);
        autoSyncTimeline.play();

        showInbox();
    }

    private void setupEmailCellFactory() {
        emailListView.setCellFactory(list -> new ListCell<>() {
            @Override
            protected void updateItem(EmailItem item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setStyle("");
                    return;
                }

                boolean isUnreadInbox = (currentFolder == Folder.INBOX && !item.read());
                String statusMark = isUnreadInbox ? "● " : "✓ ";
                String clip = (item.attachments() != null && !item.attachments().isEmpty()) ? " 📎" : "";
                String peer = (currentFolder == Folder.SENT) ? item.recipient() : item.sender();

                setText(statusMark + peer + " — " + item.subject() + clip + "\n    " + item.date());
                if (isUnreadInbox) {
                    setStyle("-fx-font-weight: bold; -fx-text-fill: #0F172A; -fx-background-color: #F0F7FF; -fx-padding: 8;");
                } else {
                    setStyle("-fx-font-weight: normal; -fx-text-fill: #475569; -fx-padding: 8;");
                }
            }
        });
    }

    @FXML
    private void showInbox() {
        currentFolder = Folder.INBOX;
        folderTitleLabel.setText("Posta in arrivo");
        updateNavStyles();
        clearSelectionAndDetails();
        currentFilteredList = new FilteredList<>(SessionContext.getInbox(), p -> true);
        emailListView.setItems(currentFilteredList);
        syncCurrentFolder(false);
    }

    @FXML
    private void showSent() {
        currentFolder = Folder.SENT;
        folderTitleLabel.setText("Posta inviata");
        updateNavStyles();
        clearSelectionAndDetails();
        currentFilteredList = new FilteredList<>(SessionContext.getSent(), p -> true);
        emailListView.setItems(currentFilteredList);
        syncCurrentFolder(false);
    }

    @FXML
    private void showTrash() {
        currentFolder = Folder.TRASH;
        folderTitleLabel.setText("Posta Eliminata (" + trashItems.size() + ")");
        updateNavStyles();
        clearSelectionAndDetails();
        currentFilteredList = new FilteredList<>(trashItems, p -> true);
        emailListView.setItems(currentFilteredList);
    }

    @FXML
    private void handleRefresh() {
        if (currentFolder == Folder.TRASH) {
            folderTitleLabel.setText("Posta Eliminata (" + trashItems.size() + ")");
        } else {
            syncCurrentFolder(false);
        }
    }

    private void syncCurrentFolder(boolean silent) {
        String token = SessionContext.getAuthToken();
        if (token == null || token.isBlank() || currentFolder == Folder.TRASH) return;

        Folder targetFolder = currentFolder;
        if (!silent) {
            setLoading(true);
        }

        new Thread(() -> {
            MailResult res = (targetFolder == Folder.INBOX)
                    ? mailService.fetchInbox(token)
                    : mailService.fetchSent(token);
            Platform.runLater(() -> {
                if (!silent) {
                    setLoading(false);
                }
                if (res.success()) {
                    if (targetFolder == Folder.INBOX) {
                        SessionContext.getInbox().setAll(res.emails());
                        updateUnreadBadge();
                    } else if (targetFolder == Folder.SENT) {
                        SessionContext.getSent().setAll(res.emails());
                    }
                } else if (!silent) {
                    setDetailVisible(true);
                    detailSubjectLabel.setText("Avviso sincronizzazione");
                    detailBodyArea.setText(res.message());
                }
            });
        }).start();
    }

    @FXML
    private void handleNewMessage() {
        try {
            App.openModal("compose", "FeiXin - Nuovo Messaggio");
            if (currentFolder != Folder.TRASH) {
                syncCurrentFolder(false);
            }
        } catch (Exception e) {
            setDetailVisible(true);
            detailSubjectLabel.setText("Errore apertura finestra composizione: " + e.getMessage());
        }
    }

    @FXML
    private void handleReply() {
        EmailItem selected = emailListView.getSelectionModel().getSelectedItem();
        if (selected == null) return;

        String targetEmail = (currentFolder == Folder.SENT) ? selected.recipient() : selected.sender();
        String defaultDomain = "@" + ClientConfig.get("mail.domain", "azienda.local");
        String cleanUser = targetEmail.endsWith(defaultDomain)
                ? targetEmail.substring(0, targetEmail.length() - defaultDomain.length())
                : targetEmail;

        String subject = selected.subject().startsWith("Re: ")
                ? selected.subject()
                : "Re: " + selected.subject();

        SessionContext.setReplyDraft(cleanUser, subject);
        handleNewMessage();
    }

    @FXML
    private void handleDelete() {
        EmailItem selected = emailListView.getSelectionModel().getSelectedItem();
        if (selected == null) return;

        clearSelectionAndDetails();

        if (currentFolder == Folder.TRASH) {
            trashItems.remove(selected);
            folderTitleLabel.setText("Posta Eliminata (" + trashItems.size() + ")");
            if (selected.id() > 0) {
                String token = SessionContext.getAuthToken();
                boolean isInboxMsg = SessionContext.getCurrentUserEmail() == null || !SessionContext.getCurrentUserEmail().equalsIgnoreCase(selected.sender());
                new Thread(() -> mailService.deleteMessage(token, selected.id(), isInboxMsg)).start();
            }
            return;
        }

        boolean wasInbox = (currentFolder == Folder.INBOX);
        if (wasInbox) {
            SessionContext.getInbox().remove(selected);
            updateUnreadBadge();
        } else {
            SessionContext.getSent().remove(selected);
        }

        if (!trashItems.contains(selected)) {
            trashItems.add(0, selected);
        }

        if (selected.id() > 0) {
            String token = SessionContext.getAuthToken();
            new Thread(() -> mailService.deleteMessage(token, selected.id(), wasInbox)).start();
        }
    }

    @FXML
    private void handleRestore() {
        EmailItem selected = emailListView.getSelectionModel().getSelectedItem();
        if (selected == null || currentFolder != Folder.TRASH) return;

        trashItems.remove(selected);
        String myEmail = SessionContext.getCurrentUserEmail();
        if (myEmail != null && myEmail.equalsIgnoreCase(selected.sender())) {
            SessionContext.getSent().add(0, selected);
        } else {
            SessionContext.getInbox().add(0, selected);
            updateUnreadBadge();
        }
        folderTitleLabel.setText("Posta Eliminata (" + trashItems.size() + ")");
        clearSelectionAndDetails();
    }

    @FXML
    private void handleDownloadAttachment() {
        EmailItem selected = emailListView.getSelectionModel().getSelectedItem();
        if (selected == null || selected.attachments() == null || selected.attachments().isEmpty()) return;

        Allegato att = selected.attachments().get(0);
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Salva allegato");
        chooser.setInitialFileName(att.getNomeFile());
        File dest = chooser.showSaveDialog(emailListView.getScene().getWindow());
        if (dest != null) {
            try {
                byte[] data = Base64.getDecoder().decode(att.getContenutoBase64());
                Files.write(dest.toPath(), data);
            } catch (Exception ex) {
                detailBodyArea.setText("Errore salvataggio allegato: " + ex.getMessage());
            }
        }
    }

    @FXML
    private void handleLogout() throws Exception {
        if (autoSyncTimeline != null) {
            autoSyncTimeline.stop();
        }
        String token = SessionContext.getAuthToken();
        SessionContext.clear();
        new Thread(() -> authService.logout(token)).start();
        App.setRoot("login");
    }

    private void setDetailVisible(boolean visible) {
        detailContainer.setVisible(visible);
        detailContainer.setManaged(visible);
        emptyStateBox.setVisible(!visible);
        emptyStateBox.setManaged(!visible);

        boolean inTrash = (currentFolder == Folder.TRASH);
        replyButton.setVisible(!inTrash);
        replyButton.setManaged(!inTrash);
        restoreButton.setVisible(inTrash);
        restoreButton.setManaged(inTrash);
        deleteButton.setText(inTrash ? "Elimina definitivamente" : "Elimina");
    }

    private void clearSelectionAndDetails() {
        emailListView.getSelectionModel().clearSelection();
        detailSubjectLabel.setText("");
        detailSenderLabel.setText("");
        detailDateLabel.setText("");
        detailBodyArea.clear();
        attachmentsBox.setVisible(false);
        attachmentsBox.setManaged(false);
        setDetailVisible(false);
    }

    private void setLoading(boolean loading) {
        loadingSpinner.setVisible(loading);
        loadingSpinner.setManaged(loading);
        refreshButton.setDisable(loading);
    }

    private void updateNavStyles() {
        inboxNavButton.setStyle(currentFolder == Folder.INBOX ? NAV_ACTIVE : NAV_IDLE);
        sentNavButton.setStyle(currentFolder == Folder.SENT ? NAV_ACTIVE : NAV_IDLE);
        trashNavButton.setStyle(currentFolder == Folder.TRASH ? NAV_ACTIVE : NAV_IDLE);
    }

    private void updateUnreadBadge() {
        long unread = SessionContext.getInbox().stream().filter(m -> !m.read()).count();
        inboxNavButton.setText(unread > 0 ? "Posta in arrivo (" + unread + ")" : "Posta in arrivo");
    }

    private String stripBasicHtml(String text) {
        if (text == null) return "";
        return text.replaceAll("(?i)<br\\s*/?>", "\n")
                   .replaceAll("(?i)</p>", "\n\n")
                   .replaceAll("<[^>]+>", "")
                   .trim();
    }
}