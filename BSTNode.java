package phase2;

public class BSTNode<K,T> {

	public K key;
	public T data;
	public BSTNode <K,T> left;
	public BSTNode <K,T> right;
	
	public BSTNode() {
		this.key = null;
	    this.data = null;
	    this.left = null;
	    this.right = null;
	}

	public BSTNode(K key, T data) {
        this.key = key;
        this.data = data;
        this.left = null;
        this.right = null;}
}
