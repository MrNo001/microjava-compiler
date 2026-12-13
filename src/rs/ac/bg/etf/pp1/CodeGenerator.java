package rs.ac.bg.etf.pp1;

import java.lang.invoke.MethodType;

import rs.ac.bg.etf.pp1.CounterVisitor.FormParamCounter;
import rs.ac.bg.etf.pp1.CounterVisitor.VarCounter;
import rs.ac.bg.etf.pp1.ast.*;
import rs.etf.pp1.mj.runtime.Code;
import rs.etf.pp1.symboltable.Tab;
import rs.etf.pp1.symboltable.concepts.*;
import rs.ac.bg.etf.pp1.SemanticPass;
import java.util.List;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Stack;

public class CodeGenerator extends VisitorAdaptor {
	
	
	private Map<String, Obj> varUtils;

	public CodeGenerator(Map<String, Obj> VarUtils) {
		this.varUtils = VarUtils;
		
		
	}
	
	public static class CondScope {
		public final List<Integer> thenPatchLocations = new ArrayList<>();
		public final List<Integer> elsePatchLocations = new ArrayList<>();
	}

	public static class ForScope {
		public int condTestLocation, updateLocation;
		public final List<Integer> breakPatchLocations = new ArrayList<>();
	}
	
	private final Stack<CondScope> condScopes = new Stack<>();
	private final Stack<ForScope> forScopes = new Stack<>();
	
	private int mainPc;
	
	public int getMainPc(){
		return mainPc;
	}
	
	
	@Override
	public void visit(Program prog) {
		Code.dataSize = prog.getProgName().obj.getLocalSymbols().size();
	}
	
	
	//------------------------Statements
	@Override
	public void visit(PrintStatement printStmt){
		
		if((printStmt.getExpr().struct == Tab.intType) || (printStmt.getExpr().struct == MyTab.boolType)) {
			Code.loadConst(5);
			Code.put(Code.print);
		}
		else {
			Code.loadConst(5);
			Code.put(Code.bprint);
		}
		//System.out.println("Obradili print");
	}
	
	@Override
	public void visit(ReadStatement stmt) {
		if (stmt.getDesignator().obj.getType() == Tab.intType)
			Code.put(Code.read);
		else
			Code.put(Code.bread);

		Code.store(stmt.getDesignator().obj);
	}
	
	@Override
	public void visit(PrintWidthStatement printStmt)
	{
		
		Code.loadConst(printStmt.getWidth());
		if((printStmt.getExpr().struct == Tab.intType) || (printStmt.getExpr().struct == MyTab.boolType)) {
			Code.put(Code.print);
		}
		else {
			Code.put(Code.bprint);
		}
		//System.out.println("Obradili Print Width");
	}
	
	public void visit(ReturnExpr returnExpr){
		Code.put(Code.exit);
		Code.put(Code.return_);
		//System.out.println("Obradili retExpr");
	}
	
	public void visit(ReturnNoExpr returnNoExpr){
		Code.put(Code.exit);
		Code.put(Code.return_);
		//System.out.println("Obradili retNoExpr");
	}
	
	@Override
	public void visit(ContinueStatement continueStatement) {
		Code.putJump(forScopes.peek().updateLocation);
	}

	@Override
	public void visit(BreakStatement brekStatement) {
		Code.putJump(0);
		forScopes.peek().breakPatchLocations.add(Code.pc - 2);
	}
	//-------------------------DesignatorStatement
	
	@Override
	public void visit(DesignatorStatementAssignNoError desStmtAssign)

	{
	
		Code.store(desStmtAssign.getDesignator().obj);
		//System.out.println("Obradili Assign za promenljivu "+desStmtAssign.getDesignator().obj.getName());
	}
	
    @Override
    public void visit(DesignatorStatementInc incrDesignatorStatement) {
    	Code.load(incrDesignatorStatement.getDesignator().obj);
    	Code.loadConst(1);
		Code.put(Code.add);
		Code.store(incrDesignatorStatement.getDesignator().obj);
       }
    
    @Override
    public void visit(DesignatorStatementDec decrDesignatorStatement) {
    	Code.load(decrDesignatorStatement.getDesignator().obj);
    	Code.loadConst(1);
		Code.put(Code.sub);
		Code.store(decrDesignatorStatement.getDesignator().obj);
    }
	
    @Override
    public void visit(ArrayElemAcessDesignatorLBracket arrAcessDesignatorLBracket) {
        SyntaxNode parent = arrAcessDesignatorLBracket.getParent();
        if(!(((ArrayElemAccessDesignator)parent).getDesignator() instanceof ArrayElemAccessDesignator))
        {
        	Code.load(((ArrayElemAccessDesignator) parent).getDesignator().obj);
        }
        
    }
    
	public void visit(FactorFunction funcCall){
		Obj functionObj = funcCall.getDesignator().obj;
		
		String name=functionObj.getName();
		
		//System.out.println("F-ja ime pozvana "+name);
		
		switch (name) {
		case "len":
			Code.put(Code.arraylength);
			return;
		case "chr"://System.out.println("Obradili chr f-ju");
		case "ord"://System.out.println("Obradili ord f-ju");
			return;
		}
		
		
		
		int offset = functionObj.getAdr() - Code.pc;
		Code.put(Code.call);
		
		Code.put2(offset);
		//System.out.println("Obradili factorFunc");
	}
	
	public void visit(DesignatorStatementMethodCall procCall){
	
		Obj functionObj = procCall.getDesignator().obj;
		
		String name=functionObj.getName();
		
		//System.out.println("F-ja ime pozvana "+name);
		
		switch (name) {
		case "len":
			Code.put(Code.arraylength);
			return;
		case "chr"://System.out.println("Obradili chr f-ju");
		case "ord"://System.out.println("Obradili ord f-ju");
			return;
		}
		
		int offset = functionObj.getAdr() - Code.pc;
		Code.put(Code.call);
		Code.put2(offset);
		if(procCall.getDesignator().obj.getType() != Tab.noType){
			Code.put(Code.pop);
		}
		System.out.println("Obradili DesStmtMethodCall");
	}
    
	@Override
	public void visit(DesignatorStatementUnpackArr stmt) {
		
		//Poslednji clan liste stavljamo u visit metodi Designator-a
		Code.load(stmt.getDesignator().obj);
		
		
		ArrayList<Obj> elements = new ArrayList<Obj>();
		Obj trenutniIndex=varUtils.get("helperA");
		Obj duzina=varUtils.get("helperB");
		Obj NizDes=stmt.getDesignator().obj; //odakle kopiramo elemente
		
		int type=stmt.getDesignator().obj.getType().getElemType().getKind(); //tip promenljive koju kopiramo
		
		stmt.getArrayUnpackDesignators().traverseBottomUp(new VisitorAdaptor() {
			
			@Override
			public void visit(ElemDes optDes) {
				elements.add(optDes.getDesignator().obj);
			}

			@Override
			public void visit(SkippedDes optEmpty) {
				elements.add(Tab.noObj);
			}
		});

		int size=elements.size(); //broj promenljivih u koje kopiramo(bez poslednjeg niza)
		
		Code.put(Code.dup_x1);
		Code.put(Code.dup);
		Code.put(Code.arraylength);
		Code.loadConst(size);
		int popravna=Code.pc+1;
		Code.putFalseJump(Code.le, 0);
		Code.put(Code.trap);
		Code.put(2);
		Code.fixup(popravna);
		
		
		
		Code.loadConst(0);
		Code.store(trenutniIndex);//Inicijalizuj index

		Code.load(NizDes);
		Code.put(Code.arraylength);
		Code.loadConst(size);
		Code.put(Code.sub);
		Code.store(duzina);//init duzina
		
		//------------------------- Do ovde Init
		
		int copyStartAddr = Code.pc;

		Code.load(trenutniIndex);
		Code.load(duzina);
		Code.putFalseJump(Code.lt, 0);
		int jumpAddr = Code.pc - 2;

		Code.put(Code.dup2); 			// arrX arrY
		Code.load(trenutniIndex); 		// arrX arrY index
		Code.put(Code.dup_x1);			// arrX index arrY index
		Code.loadConst(size); 			// arrX index arrY index T	(T->pomeraj)
		Code.put(Code.add); 			// arrX index arrY index + T
		if (type == Tab.charType.getKind()) {
			Code.put(Code.baload);	// arrX index arrY[index+T]
			Code.put(Code.bastore); 
		} else {
			Code.put(Code.aload);
			Code.put(Code.astore);
		}
		

		Code.load(trenutniIndex);
		Code.loadConst(1);
		Code.put(Code.add);
		Code.store(trenutniIndex);

		Code.putJump(copyStartAddr);

		Code.fixup(jumpAddr);

		Code.put(Code.pop);
		Code.put(Code.pop);
		
		
		//--------------Obradi elem u obrnutom redosledu(zbog Expr na estack)
		
		for (var i = size - 1; i >= 0; i--) {
			var target = elements.get(size-1-i);
			if (target == Tab.noObj)
				continue;
			//System.out.println("Otpakujemo u promenljivu "+target.getName());
			Code.put(target.getKind() == Obj.Elem ? Code.dup_x2 : Code.dup);//Ovde treba da pripremimo stvari..
			
			Code.loadConst(i);
			Code.put(type == Tab.charType.getKind() ? Code.baload : Code.aload); //Ovde dohvatimo elem koji ucitavamo
			Code.store(target);
		}
		
		
		Code.put(Code.pop);//Skini pozlednji niz sa esteka
	}
	
	
	//--------------------------------ForStatemetns
	
	@Override
	public void visit(CondFactShorter factExpr) {
		Code.loadConst(0);
		Code.putFalseJump(Code.ne, 0);
		condScopes.peek().elsePatchLocations.add(Code.pc - 2);
	}

	@Override
	public void visit(CondFactLonger comparison) {
		if (comparison.getRelop() instanceof Equal)
			Code.putFalseJump(Code.eq, 0);
		else if (comparison.getRelop() instanceof NotEqual)
			Code.putFalseJump(Code.ne, 0);
		else if (comparison.getRelop() instanceof Greater)
			Code.putFalseJump(Code.gt, 0);
		else if (comparison.getRelop() instanceof GreaterEQ)
			Code.putFalseJump(Code.ge, 0);
		else if (comparison.getRelop() instanceof Less)
			Code.putFalseJump(Code.lt, 0);
		else
			Code.putFalseJump(Code.le, 0);

		condScopes.peek().elsePatchLocations.add(Code.pc - 2);
	}
    
	@Override
	public void visit(ForBeforeCond beforeCond) {
		forScopes.push(new ForScope());
		condScopes.push(new CondScope());

		forScopes.peek().condTestLocation = Code.pc;
	}

	@Override
	public void visit(ForAfterCond afterCond) {
		Code.putJump(0);

		condScopes.peek().thenPatchLocations.add(Code.pc - 2);
		forScopes.peek().updateLocation = Code.pc;
	}
	
	
	@Override
	public void visit(ForBeforeStatement sign) {
		Code.putJump(forScopes.peek().condTestLocation);
		condScopes.peek().thenPatchLocations.forEach(Code::fixup);
		condScopes.peek().thenPatchLocations.clear();
	}
	
	
	@Override
	public void visit(ForStatement stmt) {
		var forScope = forScopes.pop();
		var condScope = condScopes.pop();

		Code.putJump(forScope.updateLocation);

		condScope.elsePatchLocations.forEach(Code::fixup);
		forScope.breakPatchLocations.forEach(Code::fixup);
	}
	
	//---------------------------------IfStatements
	@Override
	public void visit(ConditionOrOp op) {
		Code.putJump(0);

		var topScope = condScopes.peek();
		topScope.thenPatchLocations.add(Code.pc - 2);
		topScope.elsePatchLocations.forEach(Code::fixup);
		topScope.elsePatchLocations.clear();
	}
	
	@Override
	public void visit(IfBeforeCond beforeCond) {
		condScopes.push(new CondScope());
	}

	@Override
	public void visit(IfAfterCond afterCond) {
		condScopes.peek().thenPatchLocations.forEach(Code::fixup);
		condScopes.peek().thenPatchLocations.clear();
	}

	@Override
	public void visit(IfElseStart elseStart) {
		Code.putJump(0);

		var topScope = condScopes.peek();
		topScope.thenPatchLocations.add(Code.pc - 2);
		topScope.elsePatchLocations.forEach(Code::fixup);
	}

	
	@Override
	public void visit(IfStatement stmt) {
		condScopes.pop().elsePatchLocations.forEach(Code::fixup);
	}

	@Override
	public void visit(IfElseStatement stmt) {
		condScopes.pop().thenPatchLocations.forEach(Code::fixup);
	}
	
	
	//--------------------------Factor

    @Override
    public void visit(FactorInt intFactor) {
        Code.load(intFactor.obj);
        //System.out.println("Obradili FactorInt");
    }

    @Override
    public void visit(FactorChar charFactor) {
        Code.load(charFactor.obj);
        //System.out.println("Obradili FactorChar");
    }

    @Override
    public void visit(FactorBool boolFactor) {
        Code.load(boolFactor.obj);
       // System.out.println("Obradili FactorBool");
    }
    
    public void visit(FactorDes desFactor)
    {
    	Code.load(desFactor.obj);
    	//System.out.println("Obradili FactorDes "+desFactor.obj.getName()+"na liniji "+desFactor.getLine());
    }
    
    @Override
    public void visit(FactorNewArray newFactor)
    {
    	Code.put(Code.newarray);
    	int size = 1;
		if (newFactor.getType().struct == Tab.charType)
			size = 0;

		Code.put(size);
		
    	//System.out.println("Obradjen Array");
    }
   

   public void visit(FactorNewMatrix newFactor)
    {
    	int size = 1;
		if (newFactor.getType().struct == Tab.charType)
			size = 0;
		Obj X=varUtils.get("helperA");
		Obj Y=varUtils.get("helperB");
		Obj Adr=varUtils.get("helperC");
    	Code.store(Y);
    	Code.store(X);
    	Code.load(X);
    	Code.put(Code.newarray);
    	Code.put(1);
    	Code.store(Adr);
    	int SetupUslova=Code.pc;
    	Code.load(X);
    	Code.loadConst(0);
    	Code.putFalseJump(Code.gt, 0);
    	int ProveraUslovaPc=Code.pc-2;
    	Code.load(Adr);
    	Code.load(X);
    	Code.loadConst(1);
    	Code.put(Code.sub);
    	Code.load(Y);
    	Code.put(Code.newarray);
    	Code.put(size);
    	Code.put(Code.astore);
    	Code.load(X);
    	Code.loadConst(1);
    	Code.put(Code.sub);
    	Code.store(X);
    	Code.putJump(SetupUslova);
    	Code.fixup(ProveraUslovaPc);
    	Code.load(Adr);
    	
    	//System.out.println("Provera uslova pc "+ProveraUslovaPc);
    	
    	
    }

    //-------------------------Method
    @Override
	public void visit(MethodDeclNameType methodTypeName){
			
			if("main".equalsIgnoreCase(methodTypeName.getMethodName())){
				mainPc = Code.pc;
			}
			methodTypeName.obj.setAdr(Code.pc);
			// Collect arguments and local variables
			SyntaxNode methodNode = methodTypeName.getParent();
		
			VarCounter varCnt = new VarCounter();
			methodNode.traverseTopDown(varCnt);
			
			FormParamCounter fpCnt = new FormParamCounter();
			methodNode.traverseTopDown(fpCnt);
			//System.out.println(fpCnt.getCount()+varCnt.getCount()+" Koliko ima promenljivih f-ja "+methodTypeName.getMethodName());
			// Generate the entry
			Code.put(Code.enter);
			Code.put(fpCnt.getCount());
			Code.put(fpCnt.getCount() + varCnt.getCount());
		
		}
	
	public void visit(MethodDeclNameVoid methodTypeName){
		
		if("main".equalsIgnoreCase(methodTypeName.getMethodName())){
			mainPc = Code.pc;
		}
		methodTypeName.obj.setAdr(Code.pc);
		// Collect arguments and local variables
		SyntaxNode methodNode = methodTypeName.getParent();
	
		VarCounter varCnt = new VarCounter();
		methodNode.traverseTopDown(varCnt);
		
		
		FormParamCounter fpCnt = new FormParamCounter();
		methodNode.traverseTopDown(fpCnt);
		//System.out.println(fpCnt.getCount()+varCnt.getCount()+" Koliko ima promenljivih f-ja "+methodTypeName.getMethodName());
		
		// Generate the entry
		Code.put(Code.enter);
		Code.put(fpCnt.getCount());
		Code.put(fpCnt.getCount() + varCnt.getCount());
	
	}

	@Override
	public void visit(MethodDecl methodDecl) {
		if (methodDecl.getMethodDeclName() instanceof MethodDeclNameType) {
			Code.put(Code.trap);
			Code.put(1);
		} else {
			Code.put(Code.exit);
			Code.put(Code.return_);
		}
	}
	
	//--------------------------Designators
	
	@Override
	public void visit(ArrayElemAccessDesignator des)//Ovo je samo za Arr
	{
	
		if(des.getDesignator() instanceof IdentDesignator && des.getParent() instanceof ArrayElemAccessDesignator )
		{
			Code.put(Code.aload);
		}
	}
	
	public void visit(IdentDesignator des)
	{
		if(des.getParent() instanceof ArrayRemainderDes)
		{
			Code.load(des.obj);
		}
	}
	//-------------------------Expr
	public void visit(ExprTermSum expr)
	{
		if(expr.getAddop() instanceof Plus)
		{
			Code.put(Code.add);
		}
		else
		{
			Code.put(Code.sub);
		}
	}
	public void visit(ExprTermNeg expr)
	{
		/*Code.put(Code.const_m1);
		Code.put(Code.mul);*/
		Code.put(Code.neg);
	}

	//-------------------------Term
	@Override
	public void visit(TermMany term)
	{
		if(term.getMulop() instanceof Mult)
		{
			Code.put(Code.mul);
		}
		else if(term.getMulop() instanceof Div)
		{
			Code.put(Code.div);
		}
		else
		{
			Code.put(Code.div);
		}
	}

}

