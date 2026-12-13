package rs.ac.bg.etf.pp1;

import java.lang.invoke.MethodType;

import org.apache.log4j.Logger;

import rs.ac.bg.etf.pp1.ast.*;
import rs.etf.pp1.symboltable.*;
import rs.etf.pp1.symboltable.concepts.*;
import rs.etf.pp1.symboltable.factory.SymbolTableFactory.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import rs.ac.bg.etf.pp1.MyDumpVisitor;

public class SemanticPass extends VisitorAdaptor {
	
	public final Map<String, Obj> VarUtils = new HashMap<>();
	
	public String toString(Obj o)
	{
		StringBuilder output = new StringBuilder();
		output.append("Kind:"+o.getKind()+"  ;");
		output.append("Name:"+o.getName()+"  ;");
		output.append("Type:"+o.getType().getKind()+" \n");
		return output.toString();
	}
	
	
	private enum ScopeType {
        UNIVERSE, PROGRAM, GLOBAL_METHOD, CLASS, CLASS_METHOD
    }
	private ScopeType currentScopeType=ScopeType.UNIVERSE;

	Obj currentMethod = null;
	Obj currentClass = null;
	Obj currentDesignator = null;
	
	Struct currentUnpackType=null;
	Struct currentType = null;
	
	boolean errorDetected = false;
	
	int nVars=0;
	int nConst=0;
	int nGlobals=0;
	int nFuncCalls=0;
	int nArrayAccess=0;
	int nFormalArgUsage=0;
	
	
	int loopCnt=0;
	int methodParamCount=0;
	
	boolean InitializingStaticVars=false;
	
	MyDumpVisitor DumpVisitor=new MyDumpVisitor();

	
	public void Statistika()
	{
		System.out.println("=================STATISTIKA=================\n");
		System.out.println(nConst+"   Broj konstanti");
		System.out.println(nGlobals+"  Broj globalnih promenljivih: ");
		System.out.println(nVars+"  Broj lokalnih promenljivih: ");
		System.out.println(nFuncCalls+"   Broj poziva f-je u main-u");
		System.out.println(nArrayAccess+"   Broj pristupa nizu");
		System.out.println(nFormalArgUsage+"   Broj koriscenja formalnog parametra");
		System.out.println("");
		System.out.println("");
	}
	
	Logger log = Logger.getLogger(getClass());
	

	public void report_error(String message, SyntaxNode info) {
		errorDetected = true;
		StringBuilder msg = new StringBuilder(message);
		int line = (info == null) ? 0: info.getLine();
		if (line != 0)
			msg.append (" na liniji ").append(line);
		log.error(msg.toString());
	}

	public void report_info(String message, SyntaxNode info) {
		StringBuilder msg = new StringBuilder(message); 
		int line = (info == null) ? 0: info.getLine();
		if (line != 0)
			msg.append (" na liniji ").append(line);
		log.info(msg.toString());
	}
	
	
	
	public void visit(ProgName progName){
		report_info("Usao u progName ", null);
    	progName.obj = Tab.insert(Obj.Prog, progName.getProgName(), Tab.noType);
    	Tab.openScope();
		VarUtils.put("helperA",Tab.insert(Obj.Var, "$helperA", Tab.intType));
		VarUtils.put("helperB",Tab.insert(Obj.Var, "$helperB", Tab.intType));
		VarUtils.put("helperC",Tab.insert(Obj.Var, "$helperC", Tab.intType));

        currentScopeType = ScopeType.PROGRAM;
    }
	
	public void visit(Program program){
   	  	
    	nGlobals = Tab.currentScope.getnVars()-3;
		Obj main = Tab.find("main");

		if(main != Tab.noObj  &&	main.getKind() == Obj.Meth &&	main.getType() == Tab.noType &&	main.getLevel() == 0) 
			report_info("Main ispravno deklarisan", null);
		else
			report_error(": void main() neispravno deklarisan.", null);
		
		Tab.chainLocalSymbols(program.getProgName().obj);
		Tab.closeScope();
    }
	
	
//--------------------ConstNT
	
	@Override 
	public void visit(Numm num)
	{
		num.struct=Tab.intType;
		//report_info("Uspesno dodata struktura int", null);
	}
	@Override 
	public void visit(Bool bool)
	{
		bool.struct=MyTab.boolType;
		//report_info("Uspesno dodata struktura bool", null);
	}
	@Override 
	public void visit(Char c)
	{
		c.struct=Tab.charType;
		//report_info("Uspesno dodata struktura char", null);
	}
	
	
//--------------------Const	
	
	public void visit(ConstAssignment constAssign)
	{
		String name = constAssign.getIdent();
		Obj constNode = Tab.find(name);
		nConst++;
		
		if(constNode != Tab.noObj) {
			report_error(" GRESKA na liniji: "  + constAssign.getLine() + ". Vec postoji konstanta sa " + name + " imenom.", null);
			return;
		}
		
		if(constAssign.getConstNT().struct==null)
		{
			return;
		}
		
		if(constAssign.getConstNT().struct.getKind() == currentType.getKind()) {
			constNode = Tab.insert(Obj.Con, constAssign.getIdent(), currentType);
			report_info("Kreirana je konstanta " + name, constAssign);
			ConstNT value=constAssign.getConstNT();
			if(constAssign.getConstNT().struct.getKind()==Tab.intType.getKind())
			{
				Numm num=(Numm) value;
				constNode.setAdr(num.getValue());
			}
			else if(constAssign.getConstNT().struct.getKind()==MyTab.boolType.getKind())
			{
				Bool bool=(Bool) value;
				if(bool.getValue()==true)
				{
					constNode.setAdr(1);
				}
				else
				{
					constNode.setAdr(0);
				}
				
			}
			else if(constAssign.getConstNT().struct.getKind()==Tab.intType.getKind())
			{
				Char c=(Char) value;
				constNode.setAdr(c.getValue());
			}
		}
		else {
			report_error(" GRESKA na liniji: "  + constAssign.getLine() + ". Konstanta " + name + " je pogresnog tipa. ", null);
			report_error(" Dobijeni tip: "  + constAssign.getConstNT().struct.getKind() + ". Trazeni tip " + currentType.getKind() + "  ", null);
			return;
		}
		
	}
	
	@Override
	public void visit(ConstTypeName constTypeName)
	{
		
		if(currentType != Tab.intType && currentType != Tab.charType && currentType != MyTab.boolType) {
			report_error(" GRESKA na liniji: "  + constTypeName.getLine() + ". Konstanta je pogresnog tipa.", null);
			return;
		}
		
	}
	
	
	
//--------------------------Type	
	 public void visit(Type type) {
		 
		 Obj typeNode = Tab.find(type.getTypeName());
		 
	    	if(typeNode == Tab.noObj){
	    		report_error("Nije pronadjen tip " + type.getTypeName() + " u tabeli simbola! Na liniji "+type.getLine(), null);
	    		type.struct = Tab.noType;
	    	}else{
	    		if(Obj.Type == typeNode.getKind()){
	    			type.struct = typeNode.getType();
	    			currentType=typeNode.getType();
	    		}else{
	    			report_error("Greska: Ime " + type.getTypeName() + " ne predstavlja tip!", type);
	    			type.struct = Tab.noType;
	    		}
	    	}
	    }
	 

//---------------------------Class
	 
	 @Override
	 public void visit(ClassName className) {
			String name = className.getName();
			Obj classNode = Tab.find(name);
			
			if(classNode != Tab.noObj) {
				report_error(" GRESKA na liniji: " + className.getLine() + ". Klasa sa imenom " + name + " je vec deklarisana.", null); 
				className.obj = Tab.noObj;
	    		Tab.openScope();
				return;
	    	}
			
			className.obj = Tab.insert(Obj.Type, className.getName(), new Struct(Struct.Class));
			currentClass = className.obj;
			
	        Tab.openScope();
	        Tab.insert(Obj.Fld, "VTF_address", Tab.intType);
			
		}
	 
	@Override
	 public void visit(ExtendingClass exClass)
	 {
		String name = exClass.getType().getTypeName();
		Obj classNode = Tab.find(name);
		
		
		if(classNode==Tab.noObj || classNode.getType().getKind()!=Struct.Class)
		{
			report_error(" GRESKA na liniji: " + exClass.getLine() + ". Klasa tipa " + name + " ne postoji.", null);
			return;
		}
		
		
		currentClass.getType().setElementType(classNode.getType());
		
	 }
	 
	
	public void visit(ClassDecl classDecl)
	{
		currentClass=null;
	}
	
	//----------------------StaticInitializer
	
	@Override
	public void visit(StaticInitializerStart statInitStart)
	{
		InitializingStaticVars=true;
	}
	@Override
	public void visit(StaticInitializer stat)
	{
		InitializingStaticVars=false;
	}
	

    //----------------------MethodDecl
    
	public void visit(MethodDecl methDecl)
	{
		//currentMethod.setLevel(methodParamCount);
		Tab.chainLocalSymbols(currentMethod);
		Tab.closeScope();
		
		//report_info("Zavrsena obrada metode "+currentMethod.getName(), methDecl);
		
		currentMethod=null;
		methodParamCount=0;
	}
    public void visit(MethodDeclNameType methDeclName)
    {
    	
    	String name=methDeclName.getMethodName();
    	Obj methNode = Tab.find(name);
    	if(methNode!=Tab.noObj)
    	{
    		report_error("Greska! Nemoguce definisati funkciju sa imenom " + name,methDeclName);
    		return;
    	}
    	//report_info("Obradjuje se funkcija " + name, methDeclName);
    	methNode=Tab.insert(Obj.Meth, name,methDeclName.getType().struct);
    	currentMethod=methNode;
    	methDeclName.obj=methNode;
    	Tab.openScope();
    	
    }
    
    public void visit(MethodDeclNameVoid methDeclName)
    {
    	String name=methDeclName.getMethodName();
    	Obj methNode = Tab.find(name);
    	if(methNode!=Tab.noObj)
    	{
    		report_error("Greska! Nemoguce definisati funkciju sa imenom " + name,methDeclName);
    		return;
    	}
    	//report_info("Obradjuje se funkcija " + name, methDeclName);
    	methNode=Tab.insert(Obj.Meth, name,Tab.noType);
    	currentMethod=methNode;
    	methDeclName.obj=methNode;
    	Tab.openScope();
    	
    	
    }

    
    //----------------------FormPars
    
	@Override
	public void visit(FormParsId formParam) {
		
		if (Tab.currentScope.findSymbol(formParam.getParamName()) != null) {
			report_error("Parameter " + formParam.getParamName() + " redefined", formParam);
			return;
		}

		Struct type = formParam.getType().struct;

		Tab.insert(Obj.Var, formParam.getParamName(), type);
		currentMethod.setLevel(currentMethod.getLevel() + 1);
	}
	
	
	public void visit(FormParsArrayId formParam)
	{
		if (Tab.currentScope.findSymbol(formParam.getParamName()) != null) {
			report_error("Parameter " + formParam.getParamName() + " redefined", formParam);
			return;
		}

		Struct type = new Struct(Struct.Array, formParam.getType().struct);

		Tab.insert(Obj.Var, formParam.getParamName(), type);
		currentMethod.setLevel(currentMethod.getLevel() + 1);
		
	}
    //----------------------Designator
    
    
    public void visit(IdentDesignator des)
    {
    	String name=des.getIdent();
    	Obj desNode=Tab.find(name);
    	
    	if(desNode.getLevel()==1)
    	{
    		nFormalArgUsage++;
    	}

    	if(desNode==Tab.noObj || desNode.getKind()==Obj.Prog || desNode.getKind()==Obj.Type)
    	{
    	    		
    		report_error("Ne postoji designator sa imenom '" + name+"'", des);
    	}
    	currentDesignator=desNode;
    	des.obj=desNode;
    }
    
    @Override 
    public void visit(ArrayElemAccessDesignator des)
    {
    	if(des.getDesignator() instanceof IdentDesignator)
    	{
    		nArrayAccess++;
    	}
    	if(des.getDesignator().obj.getType().getKind()!=Struct.Array)
    	{
    		if(des instanceof ArrayElemAccessDesignator && ((ArrayElemAccessDesignator)des.getDesignator()).getDesignator().obj.getType().getKind()!=Struct.Array)
    		report_error("Designator nije tip niza ", des);
    	}
    	if(des.getDesignator() instanceof ArrayElemAccessDesignator) {
    		des.obj=new Obj(Obj.Elem, "", currentType);
    		return;
		}
    	des.obj=new Obj(Obj.Elem, "", currentType);
    	Obj desObj=des.getDesignator().obj;
    	
    	var sb = new StringBuilder();
		sb.append("Found identifier ");
		sb.append(desObj.getName());
		sb.append(" at line ");
		sb.append(des.getLine());
		sb.append(": ");
		desObj.accept(DumpVisitor);
		sb.append(DumpVisitor.getOutput());
		System.out.println(sb);
    }
    
    
    //---------------------------DesignatorStat
    
    @Override
    public void visit(DesignatorStatementAssignNoError des)
    {
    	Obj o=des.getDesignator().obj;
    	if(o.getKind()!=Obj.Var && o.getKind()!=Obj.Elem)
    	{
    		report_error("Los tip designatora za dodelu ", des);
    		return;
    	}
    	if(!des.getExpr().struct.assignableTo(o.getType()))
    	{
    		report_error("Nekompatibilni tipovi ", des);
    		return;
    		
    	}
    }
    
    
    
    public void visit(DesignatorStatementInc des)
    {
    	Obj o=des.getDesignator().obj;
    	if(o.getKind()!=Obj.Var && o.getKind()!=Obj.Elem)
    	{
    		report_error("Los tip designatora za incr ", des);
    		return;
    	}
    	if(o.getType()!=Tab.intType)
    	{
    		report_error("Designator ne pretstavlja tip int", des);
    		return;
    	}
    }
    
    
    
    
    @Override
    public void visit(DesignatorStatementMethodCall des)
    {
    	Obj desObj=des.getDesignator().obj;
    	if(desObj.getKind()!= Obj.Meth)
    	{
    		report_error("Metoda sa ovim imenom ne postoji", des);
    	}
    	if(!(des.getDesignator() instanceof IdentDesignator))
    	{
    		report_error("Nepravilan poziv f-je",des);
    		return;
    	}
    	nFuncCalls++;
    	var sb = new StringBuilder();
		sb.append("Found identifier ");
		sb.append(desObj.getName());
		sb.append(" at line ");
		sb.append(des.getLine());
		sb.append(": ");
		desObj.accept(DumpVisitor);
		sb.append(DumpVisitor.getOutput());
		System.out.println(sb);
    }
    
    
    
    
    public void visit(DesignatorStatementUnpackArr des)
    {
    	if(des.getDesignator().obj.getType().getKind()!=Struct.Array)
    	{
    		report_error("Designator sa desne strane nije niz",des);
    	}
    	if(currentUnpackType!=null && currentUnpackType!=des.getDesignator().obj.getType())
    	{
    		report_error("Nekompatibilni identifikatori",des);
    	}
    
    }
    @Override
    public void visit(ArrayRemainderDes des)
    {
    	if(des.getDesignator().obj.getType().getKind() != Struct.Array)
    	{
    		report_error("Designator sa desne strane nije niz",des);
    	}
    }
    
    @Override
    public void visit(ElemDes des)
    {
    	if(des.getDesignator().obj.getKind() != Obj.Elem && des.getDesignator().obj.getKind() != Obj.Var )
    	{
    		report_error("Nepravilan identifikator,nije tipa elem ili var",des);
    	}
    	if(currentUnpackType!=null && currentUnpackType!=des.getDesignator().obj.getType())
    	{
    		report_error("Nekompatibilni identifikatori",des);
    	}
    }
    
    //----------------------VarDecl
    
    @Override
    public void visit(VarId varDecl)
    {
    	
		String varName = varDecl.getId();
		Obj varNode = Tab.find(varName);
		if(varNode != Tab.noObj) {
			if(Tab.currentScope.findSymbol(varName) != null) {
				report_error(" GRESKA na liniji: "  + varDecl.getLine() + ". Promenljiva sa imenom " + varName + " je vec deklarisana.", null);
				return;
			} 
		}
		if(varNode.getLevel()==1)
		{
			nFormalArgUsage++;
		}
			
			Struct varType = currentType;
			varNode=Tab.insert(Obj.Var, varName, currentType);
			
			if(currentMethod == null && currentClass==null) {

				var sb = new StringBuilder();
				sb.append("Found identifier ");
				sb.append(varDecl.getId());
				sb.append(" at line ");
				sb.append(varDecl.getLine());
				sb.append(": ");
				varNode.accept(DumpVisitor);
				sb.append(DumpVisitor.getOutput());
				System.out.println(sb);
				nGlobals++;
	
			}
			else {
				//report_info("Kreirana lokalna promenljiva sa imenom " + varName +"I tipom " + varNode.getKind()  , varDecl);
				var sb = new StringBuilder();
				sb.append("Found identifier ");
				sb.append(varDecl.getId());
				sb.append(" at line ");
				sb.append(varDecl.getLine());
				sb.append(": ");
				varNode.accept(DumpVisitor);
				sb.append(DumpVisitor.getOutput());
				System.out.println(sb);
				nGlobals++;
				System.out.println(toString(varNode));
				nVars++;
		
			}
			
	
    }
    
    @Override
    public void visit(VarArrayId varDecl)
    {
    	String varName = varDecl.getId();
		Obj varNode = Tab.find(varName);
		if(varNode != Tab.noObj) {
			if(Tab.currentScope.findSymbol(varName) != null) {
				report_error(" GRESKA na liniji: "  + varDecl.getLine() + ". Promenljiva sa imenom " + varName + " je vec deklarisana.", null);
				return;
			} }
			
			Struct varType = currentType;
			varType = new Struct(Struct.Array, currentType);
			
			Tab.insert(Obj.Var, varName, varType);
			
			if(currentMethod == null && currentClass==null) {
				//report_info("Kreirana globalna promenljiva sa imenom " + varName +"[] ", varDecl);
				var sb = new StringBuilder();
				sb.append("Found identifier ");
				sb.append(varDecl.getId());
				sb.append(" at line ");
				sb.append(varDecl.getLine());
				sb.append(": ");
				varNode.accept(DumpVisitor);
				sb.append(DumpVisitor.getOutput());
				System.out.println(sb);
				nGlobals++;
			}
			else {
				//report_info("Kreirana lokalna promenljiva sa imenom " + varName +"[] " , varDecl);
			}
			
    }
    
    @Override
    public void visit(VarMatrixId varDecl) {
    	
    	String varName = varDecl.getId();
		Obj varNode = Tab.find(varName);
		if(varNode != Tab.noObj) {
			if(Tab.currentScope.findSymbol(varName) != null) {
				report_error(" GRESKA na liniji: "  + varDecl.getLine() + ". Promenljiva sa imenom " + varName + " je vec deklarisana.", null);
				return;
			} }
			
			Struct varType = currentType;
			varType = new Struct(Struct.Array, currentType);
			varType = new Struct(Struct.Array, varType);
			Tab.insert(Obj.Var, varName, varType);
			
			if(currentMethod == null && currentClass==null) {
				//report_info("Kreirana globalna promenljiva sa imenom " + varName+"[][] " , varDecl);
			}
			else {
				//report_info("Kreirana lokalna promenljiva sa imenom " + varName +"[][]" , varDecl);
			}
			
    	
    }
    
    
    
    
   
   
//-----------------------------------------Expr
    
    
    public void visit(TermOne term)
    {
    	if(term.getFactor().obj!=null)
    	{
    		term.struct=term.getFactor().obj.getType();
    	}
    }
    public void visit(TermMany term)
    {
    	if(term.getFactor().obj==null)
    	{
    		return;
    	}
    	if(term.getFactor().obj.getType()!=term.getTerm().struct)
    	{
    		//report_error("Nekompatibilni tipovi za term", term);
    	}
    	term.struct=term.getFactor().obj.getType();
    }
    
	@Override
	public void visit(ExprTerm term) {
		term.struct = term.getTerm().struct;
	}

	@Override
	public void visit(ExprTermSum termList) {
		if (termList.getTerm().struct != termList.getExpr().struct || termList.getExpr().struct != Tab.intType)
			report_error("Incompatible types in expression add  "+termList.getTerm().struct.getKind()+"  "+termList.getExpr().struct.getKind(), termList);

		termList.struct = Tab.intType;
	}

	@Override
	public void visit(ExprTermNeg term) {
		if (term.getTerm().struct != Tab.intType)
			report_error("Incompatible type in expression minus", term);

		term.struct = Tab.intType;
	}
   
    
//--------------------------------------------------For
    @Override
	public void visit(ForBeforeCond forSign) {
		loopCnt++;
	}

	@Override
	public void visit(ForStatement stmt) {
		loopCnt--;
	}

	@Override
	public void visit(ContinueStatement stmt) {
		if (loopCnt == 0)
			report_error("Continue statement outside of loop", stmt);
	}

	@Override
	public void visit(BreakStatement stmt) {
		if (loopCnt == 0)
			report_error("Break statement outside of loop", stmt);
	}

	
	
//---------------------------------------------------Statements
	
	@Override
	public void visit(PrintStatement stmt) {
		Struct struct = stmt.getExpr().struct;
		if (struct != Tab.intType && struct != Tab.charType && struct != MyTab.boolType)
			report_error("Nekompatibilni tip za print", stmt);
	}
       
	@Override
	public void visit(PrintWidthStatement stmt) {
		Struct struct = stmt.getExpr().struct;
		if (struct != Tab.intType && struct != Tab.charType && struct != MyTab.boolType)
			report_error("Nekompatibilni tip za print", stmt);
	}
       
	@Override
	public void visit(ReturnExpr stmt) {
		if (currentMethod == null)
			report_error("Return je izvan methoda", stmt);

		if (currentMethod.getType() != stmt.getExpr().struct)
			report_error("Return nekompatibilan tip", stmt);
	}

	@Override
	public void visit(ReturnNoExpr stmt) {
		if (currentMethod == null)
			report_error("Return je izvan methoda", stmt);

		if (currentMethod.getType() != Tab.noType)
			report_error("Ne postoji expr za ne void metodu", stmt);
	}
    
	@Override
	public void visit(ReadStatement stmt) {
		var obj = stmt.getDesignator().obj;

		switch (obj.getKind()) {
		case Obj.Var:
		case Obj.Elem:
			break;
		default:
			report_error("Objekat nije promenljiva", stmt);
			return;
		}

		if (obj.getType() != Tab.intType && obj.getType() != Tab.charType && obj.getType() != MyTab.boolType)
		{
			if(obj.getType().getElemType() != Tab.intType && obj.getType().getElemType() != Tab.charType && obj.getType().getElemType() != MyTab.boolType)
			{
				report_error("Nekompatibilan tip za read", stmt);
			}
		}
			
	}
    
    
//----------------------Factor
    
    @Override
    public void visit(FactorInt intFactor) {
        intFactor.obj = new Obj(Obj.Con, "", Tab.intType, intFactor.getValue(), 1);
    }

    @Override
    public void visit(FactorChar charFactor) {
        charFactor.obj = new Obj(Obj.Con, "", Tab.charType, charFactor.getValue(), 1);
    }

    @Override
    public void visit(FactorBool boolFactor) {
        boolFactor.obj = new Obj(Obj.Con, "", MyTab.boolType, boolFactor.getValue() ? 1 : 0, 1);
    }
    
    @Override
    public void visit(FactorDes desFactor)
    {
    	desFactor.obj=desFactor.getDesignator().obj;
    }
   
    @Override
    public void visit(FactorExpr exprFactor)
    {
    	exprFactor.obj=new Obj(Obj.Var,"",exprFactor.getExpr().struct);
    }
    
    @Override
    public void visit(FactorFunction FuncFactor)
    {
    	FuncFactor.obj=new Obj(Obj.Var,null,FuncFactor.getDesignator().obj.getType());
    	if(FuncFactor.getDesignator().obj.getKind()!=Obj.Meth)
    	{
    		report_error("Nepostojeci poziv f-je", FuncFactor);
    	}
    	
    	nFuncCalls++;

		var args = new ArrayList<Struct>();
		FuncFactor.getActParsOptional().traverseBottomUp(new VisitorAdaptor() {
			private int nestedCalls=0;
			
			@Override
			public void visit(BeforePars callBefore) {
				nestedCalls++;
			}

			@Override
			public void visit(FactorFunction call) {
				nestedCalls--;
			}

			@Override
			public void visit(ActParam param) {
				if (nestedCalls != 0)
					return;

				args.add(param.getExpr().struct);
			}
		});

		if (args.size() != FuncFactor.getDesignator().obj.getLevel()) {
			report_error("Wrong number of arguments "+args.size()+" "+FuncFactor.getDesignator().obj.getName()+" "+FuncFactor.getDesignator().obj.getLevel(), FuncFactor);
			return;
		}

		var params = FuncFactor.getDesignator().obj.getLocalSymbols().stream().limit(FuncFactor.getDesignator().obj.getLevel()).toList();
		for (var i = 0; i < params.size(); i++) {
			var arg = args.get(i);
			var param = params.get(i);

			if (!arg.assignableTo(param.getType())) {
				report_error("Incompatible argument type", FuncFactor);
				return;
			}
		}

    	
    }    
    
    public void visit(FactorNew newFactor)
    {
    	newFactor.obj=new Obj(Obj.Type, null, new Struct(Struct.Array,Tab.intType));
    }
    public void visit(FactorNewArray newFactor)
    {
    	newFactor.obj=new Obj(Obj.Var, null, new Struct(Struct.Array, newFactor.getType().struct));
    }
    public void visit(FactorNewMatrix newFactor)
    {
    	newFactor.obj=new Obj(Obj.Var, null, new Struct(Struct.Array,new Struct(Struct.Array, newFactor.getType().struct)));
    }
    
    @Override
    public void visit(FactorNewObj newFactor)
    {
    	newFactor.obj=newFactor.getFactorNew().obj;
    }
//----------------------Condition
    @Override
	public void visit(CondFactLonger condFact) {
		Struct exprType = condFact.getExpr().struct;
		if (!exprType.compatibleWith(condFact.getExpr1().struct))
			report_error("Nekompatibilni tipovi za poredjenje", condFact);

		if (exprType.getKind()==Struct.Array) {
			if (!(condFact.getRelop() instanceof Equal || condFact.getRelop() instanceof NotEqual))
				report_error("Nemoguce poredjenje za reference", condFact);
		}
	}
  
    @Override
	public void visit(CondFactShorter condFact) {
		if (condFact.getExpr().struct != MyTab.boolType)
			report_error("Izraz nije tipa bool", condFact);
	}
//--------------------------------
  //----------------------Util
    
    public boolean passed(){
    	return !errorDetected;
    }
        
}
