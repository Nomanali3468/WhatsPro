public class MessageSeenItem {
    public String jid;
    public String messageId;
    public boolean viewed;

    public MessageSeenItem() {}  // keep existing no-arg

    public MessageSeenItem(String jid, String messageId, boolean viewed) {
        this.jid = jid;
        this.messageId = messageId;
        this.viewed = viewed;
    }
}
