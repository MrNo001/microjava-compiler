package rs.ac.bg.etf.pp1;

import rs.ac.bg.etf.pp1.ast.*;


public class CounterVisitor extends VisitorAdaptor {

	protected int count;
	
	public int getCount(){
		return count;
	}
	
	public static class FormParamCounter extends CounterVisitor{
	
		public void visit(FormParsId formParamDecl){
			count++;
		}
		public void visit(FormParsArrayId formParamDecl){
			count++;
		}
	}
	
	public static class VarCounter extends CounterVisitor{
		
		public void visit(VarId varDecl){
			count++;
		}
		public void visit(VarArrayId varDecl){
			count++;
		}
	}
}
