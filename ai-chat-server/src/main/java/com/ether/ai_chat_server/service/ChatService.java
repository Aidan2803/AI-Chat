package com.ether.ai_chat_server.service;

import com.ether.ai_chat_server.client.AIClient;
import com.ether.ai_chat_server.dto.ChatChunk;
import com.ether.ai_chat_server.dto.ConversationResponse;
import com.ether.ai_chat_server.dto.MessageResponse;
import com.ether.ai_chat_server.exceptions.ConversationNotFoundException;
import com.ether.ai_chat_server.model.ApplicationUser;
import com.ether.ai_chat_server.model.Conversation;
import com.ether.ai_chat_server.model.Message;
import com.ether.ai_chat_server.model.enums.MessageType;
import com.ether.ai_chat_server.repository.ApplicationUserRepository;
import com.ether.ai_chat_server.repository.ConversationRepository;
import com.ether.ai_chat_server.repository.MessageRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class ChatService {
    private final AIClient aiClient;
    private final ConversationRepository conversationRepository;
    private final MessageRepository messageRepository;
    private final ApplicationUserRepository userRepository;

    private void createAndSaveMessage(String text, Conversation conversation, MessageType messageType){
        Message messageObj = new Message();
        messageObj.setText(text);
        messageObj.setConversation(conversation);
        messageObj.setMessageType(messageType);
        messageRepository.save(messageObj);
    }

    public ChatService(AIClient aiClient, ConversationRepository conversationRepository, MessageRepository messageRepository, ApplicationUserRepository userRepository){
        this.aiClient = aiClient;
        this.conversationRepository = conversationRepository;
        this.messageRepository = messageRepository;
        this.userRepository = userRepository;
    }

    public List<MessageResponse> buildResponseHistory(Long conversationID, String username){
        conversationRepository.findByIdAndUserUsername(conversationID, username).orElseThrow(() ->
                new ConversationNotFoundException("Could not find conversation by id for this user" + conversationID));

        return messageRepository.findByConversationIdOrderByIdAsc(conversationID)
                .stream()
                .map(m -> new MessageResponse(m.getId(), m.getText(), m.getMessageType(), m.getCreatedAt())).toList();
    }

    private List<ChatChunk> buildChatChunkListFromHistory(Long conversationID){
        return messageRepository.findByConversationIdOrderByIdAsc(conversationID)
                .stream()
                .map(m -> new ChatChunk(m.getMessageType(), m.getText())).collect(Collectors.toList());
    }

    @Transactional
    public String processMessage(String message, Long conversationID, String username){
        ApplicationUser user = userRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalStateException("Logged in user " + username + " not found"));

        Conversation conversation = conversationRepository.findByIdAndUserUsername(conversationID, username).orElseThrow(() ->
                new ConversationNotFoundException("Could not find conversation by id for this user" + conversationID));

        ChatChunk chatChunk = new ChatChunk(MessageType.user, message);
        List<ChatChunk> messages = buildChatChunkListFromHistory(conversationID);
        messages.add(chatChunk);

        String serverResponse = aiClient.ask(messages);

        createAndSaveMessage(message, conversation, MessageType.user);
        createAndSaveMessage(serverResponse, conversation, MessageType.ai);

        return serverResponse;
    }

    public Conversation createConversation(String title, String username){
        ApplicationUser user = userRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalStateException("Logged in user " + username + " not found"));

        Conversation conversation = new Conversation();
        conversation.setTitle(title);
        conversation.setUser(user);

        return conversationRepository.save(conversation);
    }

    public List<ConversationResponse> getAllConversations(String username){
        return getAllConversations(username, "descCreatedAt");
    }

    public List<ConversationResponse> getAllConversations(String username, String sortDirection){
        userRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalStateException("Logged in user " + username + " not found"));

        List<Conversation> conversations = switch (sortDirection.toLowerCase()) {
            case "asccreatedat" -> conversationRepository.findByUserUsernameOrderByCreatedAtAsc(username);
            case "desccreatedat" -> conversationRepository.findByUserUsernameOrderByCreatedAtDesc(username);
            case "asclastupdatedat" -> conversationRepository.findByUserUsernameOrderByLastUpdatedAtAsc(username);
            case "desclastupdatedat" -> conversationRepository.findByUserUsernameOrderByLastUpdatedAtDesc(username);
            default -> throw new IllegalArgumentException("Sort must be 'asc' or 'desc'");
        };

        return conversations.stream()
                .map(c -> new ConversationResponse(c.getId(), c.getTitle(), c.getCreatedAt(), c.getLastUpdatedAt()))
                .toList();
    }

    public void deleteConversation(Long id, String username){
        ApplicationUser user = userRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalStateException("Logged in user " + username + " not found"));

        if (!conversationRepository.existsByIdAndUserUsername(id, username)){
            throw new ConversationNotFoundException("Conversation " + id + "not found");
        }
        conversationRepository.deleteById(id);
    }

    @Transactional
    public void editConversationTitle(Long id, String newTitle, String username) {
        ApplicationUser user = userRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalStateException("Logged in user " + username + " not found"));

        Conversation toUpdate = conversationRepository.findByIdAndUserUsername(id, username)
                .orElseThrow(() -> new ConversationNotFoundException("Conversation " + id + " not found"));
        toUpdate.setTitle(newTitle);
    }
}
