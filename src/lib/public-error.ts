export function publicGatewayError(raw: string, fallback = "The AI service could not complete the request."): string {
  const lower = raw.toLowerCase();
  if (/unauthorized|forbidden|invalid.*key|authentication|api.?key/.test(lower)) return "The AI service could not authenticate. Contact the workspace administrator.";
  if (/429|rate.?limit|quota|insufficient|cooldown/.test(lower)) return "The current AI route has reached its usage limit. Please try again later.";
  if (/no_vision_model|vision/.test(lower) && /no|missing|unavailable|enable/.test(lower)) return "No vision-capable model is currently available. Remove the attachment or try again later.";
  if (/no.*image|image.*unavailable|media/.test(lower)) return "No image-generation model is currently available.";
  if (/max_tokens|token.*(limit|maximum|too)|context.*(length|window)/.test(lower)) return "The request exceeds the current model's token limit. Reduce the output limit or shorten the conversation.";
  if (/model.*(not found|unavailable|disabled)|no.*model/.test(lower)) return "The requested model is temporarily unavailable. Please try again later.";
  if (/timeout|timed out/.test(lower)) return "The AI service took too long to respond. Please try again.";
  console.error("Sanitized upstream AI error:", raw.slice(0, 1000));
  return fallback;
}
