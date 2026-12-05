package phase2;

public class BST <K extends Comparable<K>, T> implements IBST<K, T>{
	
	private BSTNode<K, T> root;
    private BSTNode<K, T> current;
    private int size;

    public BST() {
        root = null;
        current = null;
        size = 0;
    }
    
    @Override
    public boolean empty() {
    	return size ==0;
    }
    
    @Override
    public int size() {
    	return size;
    }
    
    @Override 
    public boolean findKey(K key) {
    	current = root;
    	
    	while(current != null) {
    		int res = key.compareTo(current.key);
    		
    		if(res == 0 )
    			return true;
    		
    		else if(res < 0)
    			current = current.left;
    		
    		else
    			current = current.right;
    	}
    	return false;
    }
    
    @Override
    public T retrieve() {
    	if(current == null)
    		return null;
    	
    	return current.data;
    }
    
    @Override
    public boolean insert(K key , T data) {
    	
    	if(findKey(key))
    		return false;
    	
    	if(root == null) {
    		root = new BSTNode<>(key , data);
    		current = root;
    		size++;
    		return true;
    	}
    	
    	BSTNode<K, T> parent = null;
    	BSTNode<K, T> q = root;
    	
    	while (q != null) {
    	    parent = q;

    	    if (key.compareTo(q.key) < 0)
    	        q = q.left;
    	    else
    	        q = q.right;
    	}
    	
    	if (key.compareTo(parent.key) < 0) {
    	    parent.left = new BSTNode<>(key, data);
    	    current = parent.left;
    	} else {
    	    parent.right = new BSTNode<>(key, data);
    	    current = parent.right;
    	}

    	size++;
    	return true;
  
    }
    
    @Override 
    public boolean removeKey(K key) {
    	
    	
    	if(!findKey(key))
    		return false;
    	
    	BSTNode<K, T> parent = null;
    	BSTNode<K, T> q = root;

    	while (q != current) {
    	    parent = q;

    	    if (current.key.compareTo(q.key) < 0)
    	        q = q.left;
    	    else
    	        q = q.right;
    	}
    	
    	// Case 1: The node to be deleted is a leaf node (has no children)
    	if (q.left == null && q.right == null) {

    	    if (parent == null)
    	        root = null;

    	    else if (parent.left == q)
    	        parent.left = null;

    	    else
    	        parent.right = null;
    	}
    	
    	// Case 2: The node to be deleted has only one child.
    	else if (q.left == null || q.right == null) {
    		
    		 BSTNode<K, T> child;
    		    if (q.left != null)
    		        child = q.left;
    		    else
    		        child = q.right;

    		    if (parent == null)
    		        root = child;

    		    else if (parent.left == q)
    		        parent.left = child;

    		    else
    		        parent.right = child;
    		}
    	
    	// Case 3: The node to be deleted has two children
    	else {
    	BSTNode<K, T> successorParent = q;
    	BSTNode<K, T> successor = q.right;

    	while (successor.left != null) {
    	    successorParent = successor;
    	    successor = successor.left;
    	}
    	
    	// Replace the deleted node's key and data.
    	q.key = successor.key;
    	q.data = successor.data;

    	// Remove the successor from its original position.
    	if (successorParent == q)
    	    successorParent.right = successor.right;
    	else
    	    successorParent.left = successor.right;

    	}
    	size--;
    	return true;
    }
    
    @Override
    public LinkedList<T> inOrder(){
    	LinkedList<T> list = new LinkedList<T>(); 
    	inOrderRec(root, list);
        return list;
    }
    
    //helper method
    private void inOrderRec(BSTNode<K, T> p, LinkedList<T> result) {
        if (p == null)
            return;

        inOrderRec(p.left, result);

        result.insert(p.data);

        inOrderRec(p.right, result);
    }
    
    @Override
    public LinkedList<T> rangeSearch(K low , K high){
    	LinkedList<T> list = new LinkedList<T>();
    	
    	rangeSearchRec(root, low, high, list);
    	return list;
    }
    
    //helper method
    private void rangeSearchRec(BSTNode<K, T> p, K low, K high, LinkedList<T> result) {
    	  if (p == null)
    	        return;

    	  if (p.key.compareTo(low) > 0)
    	        rangeSearchRec(p.left, low, high, result);

    	  if (p.key.compareTo(low) >= 0 && p.key.compareTo(high) <= 0)
    	        result.insert(p.data);

    	  if (p.key.compareTo(high) < 0)
    	        rangeSearchRec(p.right, low, high, result);
    		
    }
    
    @Override
    public int height() {
    	return heightRec(root);
    }
    
    //helper method
    private int heightRec(BSTNode<K, T> p) {

        if (p == null)
            return 0;

        int leftHeight = heightRec(p.left);
        int rightHeight = heightRec(p.right);

        if (leftHeight > rightHeight)
            return leftHeight + 1;
        else
            return rightHeight + 1;
    }
    
    @Override
    public int nbKeyComp(K key) {
        int count = 0;
        BSTNode<K, T> p = root;

        while (p != null) {

            count++;

            if (key.compareTo(p.key) == 0)
                return count;

            else if (key.compareTo(p.key) < 0)
                p = p.left;

            else
                p = p.right;
        }

        return count;
    }
    
    
	public void balance() {
	    BSTNode<K, T> old = root;
	    root = null;
	    rebuild(old);          // re-insert every key into a new AVL tree
	    current = root;        // size does not change
	}

	// In-order walk over the old tree.
	private void rebuild(BSTNode<K, T> p) {
	    if (p == null)
	        return;
	    rebuild(p.left);
	    root = avlInsert(root, p.key, p.data);
	    rebuild(p.right);
	}

	// Normal BST insert, then fixes the balance on the way back up.
	private BSTNode<K, T> avlInsert(BSTNode<K, T> p, K key, T data) {
	    if (p == null)
	        return new BSTNode<>(key, data);

	    if (key.compareTo(p.key) < 0)
	        p.left = avlInsert(p.left, key, data);
	    else
	        p.right = avlInsert(p.right, key, data);

	    int bf = heightRec(p.left) - heightRec(p.right);

	    if (bf > 1) {                                   // left heavy
	        if (key.compareTo(p.left.key) > 0)
	            p.left = rotateLeft(p.left);            // LR case
	        return rotateRight(p);                      // LL case
	    }
	    if (bf < -1) {                                  // right heavy
	        if (key.compareTo(p.right.key) < 0)
	            p.right = rotateRight(p.right);         // RL case
	        return rotateLeft(p);                       // RR case
	    }
	    return p;
	}

	private BSTNode<K, T> rotateRight(BSTNode<K, T> y) {
	    BSTNode<K, T> x = y.left;
	    y.left = x.right;
	    x.right = y;
	    return x;
	}

	private BSTNode<K, T> rotateLeft(BSTNode<K, T> x) {
	    BSTNode<K, T> y = x.right;
	    x.right = y.left;
	    y.left = x;
	    return y;
	}
	
    }
    
    
    
    
    
    
    
    
    
    
    
    
    


