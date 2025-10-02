public class MessageItem {
    public long id;
    public String message;
    public long timestamp;

    public MessageItem() {}  // keep existing no-arg

    public MessageItem(long id, String message, long timestamp) {
        this.id = id;
        this.message = message;
        this.timestamp = timestamp;
    }
}
