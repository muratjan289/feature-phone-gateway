package com.murat.featurephone.telegram;

import com.murat.featurephone.security.GatewayUserResolver;
import com.murat.featurephone.telegram.session.TelegramSessionStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.UUID;

/**
 * Handles HTTP requests for Telegram session authorization,
 * chat navigation and message submission.
 */
@Controller
@RequiredArgsConstructor
@RequestMapping("/telegram/sessions")
public class TelegramController {

    private final TelegramService telegramService;
    private final GatewayUserResolver gatewayUserResolver;

    /**
     * Creates a Telegram session for the authenticated gateway user.
     */
    @PostMapping
    public String createSession(Principal principal) {

        Long gatewayUserId =
                gatewayUserResolver.resolveUserId(principal);

        UUID sessionId =
                telegramService.createSession(gatewayUserId);

        return "redirect:/telegram/sessions/"
                + sessionId + "/auth";
    }

    /**
     * Displays the current Telegram authorization stage.
     */
    @GetMapping("/{sessionId}/auth")
    public String authPage(
            @PathVariable UUID sessionId,
            Principal principal,
            Model model
    ) {
        Long gatewayUserId =
                gatewayUserResolver.resolveUserId(principal);

        TelegramSessionStatus status =
                telegramService.getSessionStatus(
                        sessionId,
                        gatewayUserId
                );

        if (status == TelegramSessionStatus.AUTHORIZED) {
            return "redirect:/telegram/sessions/"
                    + sessionId + "/chats";
        }

        TelegramAuthorizationStage stage =
                telegramService.getAuthorizationStage(
                        sessionId,
                        gatewayUserId
                );

        model.addAttribute("sessionId", sessionId);
        model.addAttribute("status", status);
        model.addAttribute("stage", stage);

        return "telegram-auth";
    }

    /**
     * Submits a phone number for Telegram authorization.
     */
    @PostMapping("/{sessionId}/auth/phone")
    public String submitPhone(
            @PathVariable UUID sessionId,
            @RequestParam String phone,
            Principal principal
    ) {
        Long gatewayUserId =
                gatewayUserResolver.resolveUserId(principal);

        telegramService.submitPhoneNumber(
                sessionId,
                gatewayUserId,
                phone
        );

        return "redirect:/telegram/sessions/"
                + sessionId + "/auth";
    }

    /**
     * Submits a Telegram verification code.
     */
    @PostMapping("/{sessionId}/auth/code")
    public String submitCode(
            @PathVariable UUID sessionId,
            @RequestParam String code,
            Principal principal
    ) {
        Long gatewayUserId =
                gatewayUserResolver.resolveUserId(principal);

        telegramService.submitCode(
                sessionId,
                gatewayUserId,
                code
        );

        return "redirect:/telegram/sessions/"
                + sessionId + "/auth";
    }

    /**
     * Submits a Telegram two-factor authentication password.
     */
    @PostMapping("/{sessionId}/auth/password")
    public String submitPassword(
            @PathVariable UUID sessionId,
            @RequestParam String password,
            Principal principal
    ) {
        Long gatewayUserId =
                gatewayUserResolver.resolveUserId(principal);

        telegramService.submitPassword(
                sessionId,
                gatewayUserId,
                password
        );

        return "redirect:/telegram/sessions/"
                + sessionId + "/auth";
    }

    /**
     * Displays chats belonging to an authorized Telegram session.
     */
    @GetMapping("/{sessionId}/chats")
    public String chats(
            @PathVariable UUID sessionId,
            Principal principal,
            Model model
    ) {
        Long gatewayUserId =
                gatewayUserResolver.resolveUserId(principal);

        model.addAttribute("sessionId", sessionId);

        model.addAttribute(
                "chats",
                telegramService.getChats(
                        sessionId,
                        gatewayUserId
                )
        );

        return "telegram";
    }

    /**
     * Displays a Telegram chat and its recent messages.
     */
    @GetMapping("/{sessionId}/chats/{chatId}")
    public String chat(
            @PathVariable UUID sessionId,
            @PathVariable long chatId,
            Principal principal,
            Model model
    ) {
        Long gatewayUserId =
                gatewayUserResolver.resolveUserId(principal);

        model.addAttribute("sessionId", sessionId);

        model.addAttribute(
                "chat",
                telegramService.getChatById(
                        sessionId,
                        gatewayUserId,
                        chatId
                )
        );

        model.addAttribute(
                "messages",
                telegramService.getMessagesByChatId(
                        sessionId,
                        gatewayUserId,
                        chatId
                )
        );

        return "telegram-chat";
    }

    /**
     * Submits a text message through the specified Telegram session.
     */
    @PostMapping("/{sessionId}/chats/{chatId}/messages")
    public String sendMessage(
            @PathVariable UUID sessionId,
            @PathVariable long chatId,
            @RequestParam String text,
            Principal principal
    ) {
        Long gatewayUserId =
                gatewayUserResolver.resolveUserId(principal);

        telegramService.sendMessage(
                sessionId,
                gatewayUserId,
                chatId,
                text
        );

        return "redirect:/telegram/sessions/"
                + sessionId + "/chats/" + chatId;
    }
    @GetMapping
    public String sessions(Principal principal, Model model) {

        Long gatewayUserId =
                gatewayUserResolver.resolveUserId(principal);

        model.addAttribute(
                "sessions",
                telegramService.getUserSessions(gatewayUserId)
        );

        return "telegram-sessions";
    }
}